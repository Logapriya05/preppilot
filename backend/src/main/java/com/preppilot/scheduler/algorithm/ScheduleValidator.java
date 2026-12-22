package com.preppilot.scheduler.algorithm;

import com.preppilot.scheduler.model.Level;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.scheduler.model.TopicInput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Checks every hard constraint from the input and the finished tasks alone. It shares no code or state with the
 * scheduler on purpose, so a mistake there cannot hide here.
 */
public final class ScheduleValidator {
    public enum Rule {
        OUTSIDE_PLAN,
        BAD_DURATION,
        UNKNOWN_REFERENCE,
        OVER_CAPACITY,
        UNAVAILABLE_DATE,
        TOO_MANY_QUESTIONS,
        TOO_MANY_HARD,
        QUESTION_REPEATED,
        REVISION_BEFORE_PRACTICE,
        PREREQUISITE_MISSING,
        PRACTICE_BEFORE_LEARNING,
        PIN_MISSING
    }

    public record Violation(Rule rule, String detail) {}

    private ScheduleValidator() {}

    public static List<Violation> check(PlanningInput input, List<PlannedTask> tasks) {
        List<Violation> violations = new ArrayList<>();
        Map<String, TopicInput> topics =
                input.topics().stream().collect(Collectors.toMap(TopicInput::id, Function.identity()));
        Map<String, QuestionInput> questions =
                input.questions().stream().collect(Collectors.toMap(QuestionInput::id, Function.identity()));

        checkDays(input, tasks, questions, violations);

        List<PlannedTask> inOrder = tasks.stream()
                .sorted(Comparator.comparing(PlannedTask::date).thenComparing(PlannedTask::sequence))
                .toList();
        Map<String, Integer> learned = new HashMap<>();
        Map<String, Integer> practised = new HashMap<>();
        Set<String> seen = new HashSet<>(input.usedQuestions());
        for (PlannedTask task : inOrder) {
            String where = task.date() + " " + task.type() + " " + task.topicId() + " " + task.questionId();
            switch (task.type()) {
                case LEARN -> {
                    if (!topics.containsKey(task.topicId())) {
                        violations.add(new Violation(Rule.UNKNOWN_REFERENCE, where));
                        continue;
                    }
                    requirePrerequisites(input, topics.get(task.topicId()), topics, questions, learned, practised, where,
                            violations);
                    learned.merge(task.topicId(), task.minutes(), Integer::sum);
                }
                case PRACTICE -> {
                    QuestionInput question = questions.get(task.questionId());
                    if (question == null || !question.mainTopic().equals(task.topicId())
                            || !topics.keySet().containsAll(question.topicIds())) {
                        violations.add(new Violation(Rule.UNKNOWN_REFERENCE, where));
                        continue;
                    }
                    if (!seen.add(question.id())) {
                        violations.add(new Violation(Rule.QUESTION_REPEATED, where));
                    }
                    for (String tag : question.topicIds()) {
                        TopicInput topic = topics.get(tag);
                        requirePrerequisites(input, topic, topics, questions, learned, practised, where, violations);
                        if (!topic.completed() && learned.getOrDefault(tag, 0) < topic.learnMinutes()) {
                            violations.add(new Violation(Rule.PRACTICE_BEFORE_LEARNING, where + " needs " + tag));
                        }
                    }
                    practised.merge(task.topicId(), 1, Integer::sum);
                }
                case REVISION -> {
                    if (!seen.contains(task.questionId())) {
                        violations.add(new Violation(Rule.REVISION_BEFORE_PRACTICE, where));
                    }
                }
                case ASSESSMENT -> { }
            }
        }
        for (PinnedTask pin : input.pinned()) {
            boolean kept = tasks.stream().anyMatch(task -> task.pinned() && task.date().equals(pin.date())
                    && task.type() == pin.type() && Objects.equals(task.topicId(), pin.topicId())
                    && Objects.equals(task.questionId(), pin.questionId())
                    && task.minutes() == pin.minutes());
            if (!kept) {
                violations.add(new Violation(Rule.PIN_MISSING, pin.toString()));
            }
        }
        return violations;
    }

    private static void checkDays(PlanningInput input, List<PlannedTask> tasks, Map<String, QuestionInput> questions,
            List<Violation> violations) {
        Map<LocalDate, List<PlannedTask>> byDate = tasks.stream().collect(Collectors.groupingBy(PlannedTask::date));
        byDate.forEach((date, day) -> {
            if (date.isBefore(input.from()) || date.isAfter(input.to())) {
                violations.add(new Violation(Rule.OUTSIDE_PLAN, date.toString()));
            }
            if (day.stream().anyMatch(task -> task.minutes() <= 0)) {
                violations.add(new Violation(Rule.BAD_DURATION, date.toString()));
            }
            int minutes = day.stream().mapToInt(PlannedTask::minutes).sum();
            if (input.minutesOn(date) == 0) {
                violations.add(new Violation(Rule.UNAVAILABLE_DATE, date.toString()));
            } else if (minutes > input.minutesOn(date)) {
                violations.add(new Violation(Rule.OVER_CAPACITY, date + " has " + minutes + " minutes planned"));
            }
            List<PlannedTask> practice = day.stream().filter(task -> task.type() == TaskType.PRACTICE).toList();
            boolean first = date.equals(input.from());
            if (!practice.isEmpty() && practice.size() + (first ? input.earlier().questionsToday() : 0) > input.maxQuestions()) {
                violations.add(new Violation(Rule.TOO_MANY_QUESTIONS, date.toString()));
            }
            long hard = practice.stream()
                    .map(task -> questions.get(task.questionId()))
                    .filter(question -> question != null && question.level() == Level.HARD)
                    .count();
            if (hard > 0 && hard + (first ? input.earlier().hardToday() : 0) > input.maxHard()) {
                violations.add(new Violation(Rule.TOO_MANY_HARD, date.toString()));
            }
        });
    }

    /** Each prerequisite needs its learning done, and its required questions, or all it has if there are fewer. */
    private static void requirePrerequisites(PlanningInput input, TopicInput topic, Map<String, TopicInput> topics,
            Map<String, QuestionInput> questions, Map<String, Integer> learned, Map<String, Integer> practised,
            String where, List<Violation> violations) {
        for (String id : topic.prerequisites()) {
            TopicInput prerequisite = topics.get(id);
            if (prerequisite == null || prerequisite.completed()) {
                continue;
            }
            Set<String> groundwork = withGroundwork(id, topics);
            long usable = questions.values().stream()
                    .filter(question -> question.mainTopic().equals(id) && groundwork.containsAll(question.topicIds())
                            && !input.usedQuestions().contains(question.id()))
                    .count();
            if (learned.getOrDefault(id, 0) < prerequisite.learnMinutes()
                    || practised.getOrDefault(id, 0) < Math.min(prerequisite.required(), usable)) {
                violations.add(new Violation(Rule.PREREQUISITE_MISSING, where + " needs " + id));
            }
        }
    }

    private static Set<String> withGroundwork(String id, Map<String, TopicInput> topics) {
        Set<String> all = new HashSet<>();
        List<String> open = new ArrayList<>(List.of(id));
        while (!open.isEmpty()) {
            String next = open.removeLast();
            if (topics.containsKey(next) && all.add(next)) {
                open.addAll(topics.get(next).prerequisites());
            }
        }
        return all;
    }
}
