package com.preppilot.scheduler.algorithm;

import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.Finding;
import com.preppilot.scheduler.model.Finding.Code;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.Schedule;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.scheduler.model.TopicInput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Builds a schedule without Spring, a database or an LLM. docs/architecture/scheduler.md describes the method.
 *
 * <p>It tries three attempts in order and keeps the first that fits all required work: everything at an even pace,
 * then required work first, then required work first without spare time. A repair pass then evens out the days.
 */
public final class Scheduler {
    private final Policy policy;

    public Scheduler(Policy policy) {
        this.policy = policy;
    }

    /** Throws {@link TopicGraph.CycleException} if topics depend on each other. */
    public Schedule plan(PlanningInput input) {
        TopicIndex topics = new TopicIndex(input);
        List<Finding> pinConflicts = pinConflicts(input);
        TimeDemand demand = TimeDemand.of(input, topics, policy);
        long available = input.from().datesUntil(input.to().plusDays(1)).mapToLong(input::minutesOn).sum();
        if (!pinConflicts.isEmpty()) {
            return infeasible(pinConflicts, available, demand);
        }
        if (available == 0) {
            return infeasible(List.of(new Finding(Code.NO_TIME, 0, null)), available, demand);
        }
        Attempt last = null;
        for (Attempt.Mode mode : Attempt.Mode.values()) {
            last = new Attempt(input, topics, policy, mode);
            last.run();
            if (last.coversEverythingRequired() && last.pinConflicts().isEmpty()) {
                return finish(input, last, available, demand);
            }
        }
        return infeasible(last.failures(), available, demand);
    }

    private Schedule finish(PlanningInput input, Attempt attempt, long available, TimeDemand demand) {
        List<PlannedTask> tasks = Repair.evenOut(input, policy, attempt.tasks());
        List<ScheduleValidator.Violation> violations = ScheduleValidator.check(input, tasks);
        if (!violations.isEmpty()) {
            throw new IllegalStateException("The scheduler broke a hard constraint: " + violations);
        }
        List<Finding> tradeoffs = attempt.tradeoffs();
        return new Schedule(policy.version(),
                tradeoffs.isEmpty() ? Feasibility.FEASIBLE : Feasibility.FEASIBLE_WITH_TRADEOFFS,
                tasks, tradeoffs, available, demand.required(), demand.wanted(), demand.revision(), demand.tests(),
                tasks.stream().mapToLong(PlannedTask::minutes).sum());
    }

    private Schedule infeasible(List<Finding> findings, long available, TimeDemand demand) {
        return new Schedule(
                policy.version(), Feasibility.INFEASIBLE, List.of(), findings, available,
                demand.required(), demand.wanted(), demand.revision(), demand.tests(), 0);
    }

    /** Conflicts that no ordering of the other work could solve. */
    private static List<Finding> pinConflicts(PlanningInput input) {
        List<Finding> conflicts = new ArrayList<>();
        Map<String, QuestionInput> questions = new HashMap<>();
        input.questions().forEach(question -> questions.put(question.id(), question));
        Set<String> topics = input.topics().stream().map(TopicInput::id).collect(Collectors.toSet());
        Set<String> seen = new HashSet<>(input.usedQuestions());
        Map<LocalDate, List<PinnedTask>> byDate = new TreeMap<>();
        for (PinnedTask pin : input.pinned()) {
            if (pin.date().isBefore(input.from()) || pin.date().isAfter(input.to())) {
                conflicts.add(new Finding(Code.PINNED_OUTSIDE_PLAN, 0, pin.date().toString()));
                continue;
            }
            if (!isAvailable(pin, topics, questions.get(pin.questionId()))) {
                conflicts.add(new Finding(Code.PINNED_NOT_AVAILABLE, 0, pin.topicId()));
                continue;
            }
            byDate.computeIfAbsent(pin.date(), date -> new ArrayList<>()).add(pin);
            if (pin.type() == TaskType.PRACTICE && !seen.add(pin.questionId())) {
                conflicts.add(new Finding(Code.PINNED_REPEATED, 0, pin.questionId()));
            }
        }
        byDate.forEach((date, pins) -> {
            if (pins.stream().mapToInt(PinnedTask::minutes).sum() > input.minutesOn(date)) {
                conflicts.add(new Finding(Code.PINNED_OVER_CAPACITY, 0, date.toString()));
            }
            List<PinnedTask> practice = pins.stream().filter(pin -> pin.type() == TaskType.PRACTICE).toList();
            long hard = practice.stream().filter(pin -> TopicIndex.isHard(questions.get(pin.questionId()))).count();
            boolean first = date.equals(input.from());
            if (practice.size() + (first ? input.earlier().questionsToday() : 0) > input.maxQuestions() && !practice.isEmpty()
                    || hard + (first ? input.earlier().hardToday() : 0) > input.maxHard() && hard > 0) {
                conflicts.add(new Finding(Code.PINNED_OVER_QUESTION_LIMIT, 0, date.toString()));
            }
        });
        return conflicts;
    }

    /** An admin can switch off a topic or archive a question after the candidate pinned a task for it. */
    private static boolean isAvailable(PinnedTask pin, Set<String> topics, QuestionInput question) {
        return switch (pin.type()) {
            case LEARN -> topics.contains(pin.topicId());
            case PRACTICE -> question != null && question.mainTopic().equals(pin.topicId())
                    && topics.containsAll(question.topicIds());
            // A revision looks back at a question that was done, and a test has no topic.
            case REVISION, ASSESSMENT -> true;
        };
    }
}
