package com.preppilot.performance.application;

import com.preppilot.candidate.application.CandidateService;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.catalog.domain.Topic;
import com.preppilot.performance.domain.MasteryModel;
import com.preppilot.performance.domain.Mistake;
import com.preppilot.performance.domain.Outcome;
import com.preppilot.performance.domain.QuestionAttempt;
import com.preppilot.planning.application.PlanService;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.revision.application.RevisionService;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only numbers for the progress page. All days are in the candidate's own time zone. */
@Service
@Transactional(readOnly = true)
public class AnalyticsService {
    private static final int WEEKS = 8;
    private static final int DAYS = 14;

    /** Counts of attempts. Abandoned ones are not included. */
    public record Counts(int attempts, int independent, int withHints, int withSolution, int unsolved) {}

    public record ByDifficulty(Difficulty difficulty, Counts counts) {}

    /** Tasks of the active plan. missed counts open tasks from before today. */
    public record TaskCounts(int total, int done, int skipped, int missed) {}

    public record RevisionCounts(int dueToday, int overdue, int done) {}

    public record MistakeCount(Mistake mistake, int count) {}

    /**
     * Rates are null without attempts. Times cover only attempts that were timed, and the middle value is used because
     * a timer left running would distort an average. Mistakes come most frequent first, without those never made.
     */
    public record Overview(int questions, Counts counts, Double independentRate, Double hintRate,
            List<ByDifficulty> byDifficulty, Double medianMinutes, int timedAttempts, long timedMinutes,
            long estimatedMinutes, TaskCounts tasks, RevisionCounts revision, List<MistakeCount> mistakes) {}

    public record TopicProgress(String topicId, String name, int questionsTried, int questionsInTopic,
            MasteryModel.Estimate mastery) {}

    public record Week(LocalDate from, Counts counts, int tasksDone, int tasksMissed) {}

    /** solved includes questions solved with help. */
    public record Day(LocalDate date, int attempts, int solved) {}

    private final AttemptService attempts;
    private final MasteryService mastery;
    private final RevisionService revisions;
    private final PlanService plans;
    private final CatalogService catalog;
    private final CandidateService candidates;
    private final Clock clock;

    public AnalyticsService(AttemptService attempts, MasteryService mastery, RevisionService revisions,
            PlanService plans, CatalogService catalog, CandidateService candidates, Clock clock) {
        this.attempts = attempts;
        this.mastery = mastery;
        this.revisions = revisions;
        this.plans = plans;
        this.catalog = catalog;
        this.candidates = candidates;
        this.clock = clock;
    }

    public Overview overview(UUID userId) {
        LocalDate today = LocalDate.now(clock.withZone(candidates.zone(userId)));
        List<QuestionAttempt> counted = countedAttempts(userId);
        Map<String, QuestionContent> questions = questions(counted);
        Counts counts = count(counted);
        List<ByDifficulty> byDifficulty = Arrays.stream(Difficulty.values())
                .map(difficulty -> new ByDifficulty(difficulty, count(counted.stream().filter(attempt ->
                        questions.get(attempt.getQuestionId()).difficulty() == difficulty).toList())))
                .toList();
        List<QuestionAttempt> timed = counted.stream().filter(attempt -> attempt.getElapsedSeconds() != null).toList();
        double[] minutes = timed.stream().mapToDouble(attempt -> attempt.getElapsedSeconds() / 60.0).sorted().toArray();
        long estimated = timed.stream()
                .mapToLong(attempt -> questions.get(attempt.getQuestionId()).estimatedMinutes()).sum();

        List<ScheduledTask> tasks = plans.activeTasks(userId);
        TaskCounts taskCounts = new TaskCounts(tasks.size(), with(tasks, TaskStatus.DONE),
                with(tasks, TaskStatus.SKIPPED), with(before(tasks, today), TaskStatus.PENDING));
        List<LocalDate> due = revisions.active(userId).stream().map(item -> item.getDueOn()).toList();
        RevisionCounts revision = new RevisionCounts((int) due.stream().filter(today::isEqual).count(),
                (int) due.stream().filter(today::isAfter).count(), revisions.done(userId).size());

        return new Overview(questions.size(), counts, rate(counts.independent(), counts.attempts()),
                rate(counts.withHints() + counts.withSolution(), counts.attempts()), byDifficulty, median(minutes),
                timed.size(), Math.round(Arrays.stream(minutes).sum()), estimated, taskCounts, revision, mistakes(counted));
    }

    public List<TopicProgress> topics(UUID userId) {
        Map<String, MasteryModel.Estimate> estimates = mastery.estimates(userId);
        Map<String, Long> tried = questions(countedAttempts(userId)).values().stream()
                .flatMap(question -> question.topicIds().stream())
                .collect(Collectors.groupingBy(topic -> topic, Collectors.counting()));
        Map<String, Long> available = catalog.activeQuestions().stream()
                .flatMap(question -> question.content().topicIds().stream())
                .collect(Collectors.groupingBy(topic -> topic, Collectors.counting()));
        return catalog.activeTopics().stream()
                .map((Topic topic) -> new TopicProgress(topic.getId(), topic.getName(),
                        tried.getOrDefault(topic.getId(), 0L).intValue(),
                        available.getOrDefault(topic.getId(), 0L).intValue(), estimates.get(topic.getId())))
                .toList();
    }

    /** The last eight weeks, oldest first, including empty ones. */
    public List<Week> weeks(UUID userId) {
        ZoneId zone = candidates.zone(userId);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate thisWeek = monday(today);
        Map<LocalDate, List<QuestionAttempt>> byWeek = countedAttempts(userId).stream().collect(
                Collectors.groupingBy(attempt -> monday(LocalDate.ofInstant(attempt.getAttemptedAt(), zone))));
        Map<LocalDate, List<ScheduledTask>> tasksByWeek = plans.activeTasks(userId).stream()
                .collect(Collectors.groupingBy(task -> monday(task.getDate())));
        return IntStream.rangeClosed(1, WEEKS).mapToObj(n -> thisWeek.minusWeeks(WEEKS - n)).map(week -> {
            List<ScheduledTask> tasks = tasksByWeek.getOrDefault(week, List.of());
            return new Week(week, count(byWeek.getOrDefault(week, List.of())), with(tasks, TaskStatus.DONE),
                    with(before(tasks, today), TaskStatus.PENDING));
        }).toList();
    }

    /** The last fourteen days, oldest first, including empty ones. */
    public List<Day> days(UUID userId) {
        ZoneId zone = candidates.zone(userId);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        Map<LocalDate, List<QuestionAttempt>> byDay = countedAttempts(userId).stream().collect(
                Collectors.groupingBy(attempt -> LocalDate.ofInstant(attempt.getAttemptedAt(), zone)));
        return IntStream.rangeClosed(1, DAYS).mapToObj(n -> today.minusDays(DAYS - n)).map(day -> {
            List<QuestionAttempt> list = byDay.getOrDefault(day, List.of());
            return new Day(day, list.size(),
                    (int) list.stream().filter(attempt -> attempt.getOutcome().solved()).count());
        }).toList();
    }

    private List<QuestionAttempt> countedAttempts(UUID userId) {
        return attempts.all(userId).stream().filter(attempt -> attempt.getOutcome() != Outcome.ABANDONED).toList();
    }

    private Map<String, QuestionContent> questions(List<QuestionAttempt> list) {
        return catalog.questionsById(list.stream().map(QuestionAttempt::getQuestionId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Question::getId, Question::content));
    }

    private static Counts count(List<QuestionAttempt> list) {
        Map<Outcome, Long> by = list.stream()
                .collect(Collectors.groupingBy(QuestionAttempt::getOutcome, Collectors.counting()));
        return new Counts(list.size(), by.getOrDefault(Outcome.INDEPENDENT, 0L).intValue(),
                by.getOrDefault(Outcome.HINT_ASSISTED, 0L).intValue(),
                by.getOrDefault(Outcome.EDITORIAL_ASSISTED, 0L).intValue(),
                by.getOrDefault(Outcome.UNSOLVED, 0L).intValue());
    }

    private static List<MistakeCount> mistakes(List<QuestionAttempt> list) {
        Map<Mistake, Long> by = list.stream().map(QuestionAttempt::getMistake).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(mistake -> mistake, Collectors.counting()));
        return by.entrySet().stream()
                .map(entry -> new MistakeCount(entry.getKey(), entry.getValue().intValue()))
                .sorted(Comparator.comparingInt(MistakeCount::count).reversed().thenComparing(MistakeCount::mistake))
                .toList();
    }

    private static List<ScheduledTask> before(List<ScheduledTask> tasks, LocalDate date) {
        return tasks.stream().filter(task -> task.getDate().isBefore(date)).toList();
    }

    private static int with(List<ScheduledTask> tasks, TaskStatus status) {
        return (int) tasks.stream().filter(task -> task.getStatus() == status).count();
    }

    private static LocalDate monday(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static Double rate(int part, int whole) {
        return whole == 0 ? null : part / (double) whole;
    }

    static Double median(double[] sorted) {
        int n = sorted.length;
        return n == 0 ? null : (sorted[(n - 1) / 2] + sorted[n / 2]) / 2;
    }
}
