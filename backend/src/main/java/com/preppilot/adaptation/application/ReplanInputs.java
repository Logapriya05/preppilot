package com.preppilot.adaptation.application;

import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.performance.application.AttemptService;
import com.preppilot.performance.application.MasteryService;
import com.preppilot.performance.domain.Confidence;
import com.preppilot.performance.domain.MasteryModel.Estimate;
import com.preppilot.performance.domain.Outcome;
import com.preppilot.performance.domain.QuestionAttempt;
import com.preppilot.planning.application.PlanService;
import com.preppilot.planning.application.PlanningInputs;
import com.preppilot.planning.application.SpareTime;
import com.preppilot.planning.application.StartingPoint;
import com.preppilot.planning.domain.Basis;
import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.revision.application.RevisionService;
import com.preppilot.revision.domain.RevisionItem;
import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.model.Earlier;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.RevisionDue;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.scheduler.model.TopicInput;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Builds the scheduler input for the rest of a plan: today's settings and results, without what is already done. */
@Component
class ReplanInputs implements StartingPoint {
    /** Below this score a topic gets extra questions; from the other one on, no more are required. */
    static final int WEAK_SCORE = 40;
    static final int STRONG_SCORE = 75;
    private static final int EXTRA_QUESTIONS = 2;

    private final PlanningInputs inputs;
    private final PlanService plans;
    private final AttemptService attempts;
    private final MasteryService mastery;
    private final RevisionService revisions;
    private final CatalogService catalog;

    ReplanInputs(PlanningInputs inputs, PlanService plans, AttemptService attempts, MasteryService mastery,
            RevisionService revisions, CatalogService catalog) {
        this.inputs = inputs;
        this.plans = plans;
        this.attempts = attempts;
        this.mastery = mastery;
        this.revisions = revisions;
        this.catalog = catalog;
    }

    /** Keeps what is finished in the current plan, if there is one, but none of its open tasks or pins. */
    @Override
    public PlanSnapshot forNewPlan(UUID userId) {
        return build(userId, plans.activeTasks(userId).stream()
                .filter(task -> task.getStatus() != TaskStatus.PENDING).toList());
    }

    PlanSnapshot build(UUID userId, List<ScheduledTask> tasks) {
        PlanSnapshot fresh = inputs.forNewPlan(userId);
        PlanningInput base = fresh.input();
        ZoneId zone = ZoneId.of(fresh.timezone());
        LocalDate today = base.from();

        Set<String> attempted = attempts.all(userId).stream()
                .filter(attempt -> attempt.getOutcome() != Outcome.ABANDONED)
                .map(QuestionAttempt::getQuestionId).collect(Collectors.toSet());
        // A skipped question is not offered again, just like a finished one.
        Set<String> used = new HashSet<>(attempted);
        tasks.stream().filter(task -> task.getType() == TaskType.PRACTICE && task.getStatus() != TaskStatus.PENDING)
                .forEach(task -> used.add(task.getQuestionId()));
        List<RevisionItem> due = revisions.active(userId);
        Set<String> ids = new HashSet<>(used);
        due.forEach(item -> ids.add(item.getQuestionId()));
        Map<String, QuestionContent> questions = catalog.questionsById(ids).stream()
                .collect(Collectors.toMap(Question::getId, Question::content));

        List<ScheduledTask> doneToday = tasks.stream()
                .filter(task -> task.getStatus() == TaskStatus.DONE
                        && LocalDate.ofInstant(task.getCompletedAt(), zone).equals(today))
                .toList();
        Map<LocalDate, Integer> exceptions = new HashMap<>(base.exceptions());
        if (!doneToday.isEmpty()) {
            int spent = doneToday.stream().mapToInt(ScheduledTask::getEstimatedMinutes).sum();
            exceptions.put(today, Math.max(0, base.minutesOn(today) - spent));
        }
        List<ScheduledTask> practisedToday =
                doneToday.stream().filter(task -> task.getType() == TaskType.PRACTICE).toList();
        int hardToday = (int) practisedToday.stream()
                .filter(task -> questions.get(task.getQuestionId()).difficulty() == Difficulty.HARD).count();

        Map<String, Estimate> estimates = mastery.estimates(userId);
        Map<String, Integer> learned = tasks.stream()
                .filter(task -> task.getType() == TaskType.LEARN && task.getStatus() != TaskStatus.PENDING)
                .collect(Collectors.toMap(ScheduledTask::getTopicId, ScheduledTask::getEstimatedMinutes, Integer::sum));
        Map<String, Integer> practised = attempted.stream().map(questions::get)
                .collect(Collectors.toMap(question -> question.topicIds().getFirst(), question -> 1, Integer::sum));

        Map<String, Basis> basis = new HashMap<>(fresh.basis());
        basis.replaceAll((topic, own) -> !estimates.containsKey(topic) ? own
                : estimates.get(topic).confidence() == Confidence.PROVISIONAL ? Basis.RATING_AND_RESULTS : Basis.RESULTS);
        PlanningInput rest = new PlanningInput(
                        today, base.to(), base.week(), exceptions,
                        base.topics().stream().map(topic -> adjust(topic, estimates.get(topic.id()),
                                learned.getOrDefault(topic.id(), 0), practised.getOrDefault(topic.id(), 0))).toList(),
                        base.questions(), used,
                        due.stream().filter(item -> !item.getDueOn().isAfter(base.to()))
                                .map(item -> revisionDue(item, questions.get(item.getQuestionId()))).toList(),
                        tasks.stream().filter(task -> task.isPinned() && task.getStatus() == TaskStatus.PENDING
                                        && !task.getDate().isBefore(today))
                                .map(task -> new PinnedTask(task.getDate(), task.getType(), task.getTopicId(),
                                        task.getQuestionId(), task.getEstimatedMinutes()))
                                .toList(),
                        base.maxQuestions(), base.maxHard(), base.pace(), base.revisionGaps(), base.assessments(),
                        new Earlier(practisedToday.size(), hardToday, nextTest(tasks, today)));
        return new PlanSnapshot(fresh.targetRole(), fresh.targetCompany(), fresh.language(), fresh.timezone(),
                fresh.preferencesVersion(), fresh.formatVersion(), basis,
                rest.withQuestions(SpareTime.fill(rest, inputs.questions(Priority.SHOULD))));
    }

    /** Results replace the candidate's own rating as they add up: half at first, fully from three questions on. */
    private static TopicInput adjust(TopicInput topic, Estimate estimate, int learned, int practised) {
        double weakness = topic.weakness();
        int required = Math.max(0, topic.required() - practised);
        if (estimate != null) {
            double shown = 1 - estimate.score() / 100.0;
            if (estimate.confidence() == Confidence.PROVISIONAL) {
                weakness = (weakness + shown) / 2;
            } else {
                weakness = shown;
                required = estimate.score() < WEAK_SCORE ? Math.max(required, EXTRA_QUESTIONS)
                        : estimate.score() >= STRONG_SCORE ? 0 : required;
            }
        }
        return new TopicInput(topic.id(), topic.prerequisites(), Math.round(weakness * 100) / 100.0, topic.relevance(),
                Math.max(0, topic.learnMinutes() - learned), required, practised, topic.completed());
    }

    private static RevisionDue revisionDue(RevisionItem item, QuestionContent question) {
        return new RevisionDue(item.getQuestionId(), question.topicIds().getFirst(), item.getDueOn(),
                question.reviewMinutes());
    }

    /** Keeps the rhythm of tests across updates, so that updating often doesn't push them away. */
    private static LocalDate nextTest(List<ScheduledTask> tasks, LocalDate today) {
        LocalDate next = tasks.stream()
                .filter(task -> task.getType() == TaskType.ASSESSMENT && task.getStatus() != TaskStatus.PENDING)
                .map(ScheduledTask::getDate).max(LocalDate::compareTo)
                .map(last -> last.plusDays(Policy.CURRENT.testEveryDays()))
                .or(() -> tasks.stream().filter(task -> task.getType() == TaskType.ASSESSMENT)
                        .map(ScheduledTask::getDate).min(LocalDate::compareTo))
                .orElse(null);
        return next != null && next.isBefore(today) ? today : next;
    }
}
