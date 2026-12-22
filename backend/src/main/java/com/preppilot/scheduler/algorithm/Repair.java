package com.preppilot.scheduler.algorithm;

import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.ReasonCode;
import com.preppilot.scheduler.model.TaskType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Evens out the days of a finished schedule. It only moves revisions, by a day or two to a clearly lighter day, because
 * nothing else can wait on a revision except the next one of the same question. Hard constraints therefore still hold,
 * and the validator checks them again afterwards.
 */
final class Repair {
    private static final int LONGEST_WAIT = 2;

    private record Move(int task, LocalDate to, int gain) {}

    private final PlanningInput input;
    private final Policy policy;
    private final List<PlannedTask> tasks;
    private final Map<LocalDate, Integer> load = new HashMap<>();
    /** For each task, the day of the next revision of the same question, if there is one. */
    private final Map<Integer, LocalDate> nextRevision = new HashMap<>();
    private final Map<LocalDate, Integer> lastSequence = new HashMap<>();

    private Repair(PlanningInput input, Policy policy, List<PlannedTask> planned) {
        this.input = input;
        this.policy = policy;
        this.tasks = new ArrayList<>(planned);
        Map<String, Integer> latest = new HashMap<>();
        for (int i = 0; i < tasks.size(); i++) {
            PlannedTask task = tasks.get(i);
            load.merge(task.date(), task.minutes(), Integer::sum);
            lastSequence.merge(task.date(), task.sequence(), Math::max);
            if (task.type() == TaskType.REVISION) {
                Integer before = latest.put(task.questionId(), i);
                if (before != null) {
                    nextRevision.put(before, task.date());
                }
            }
        }
    }

    static List<PlannedTask> evenOut(PlanningInput input, Policy policy, List<PlannedTask> planned) {
        Repair repair = new Repair(input, policy, planned);
        // Each task moves at most once, so the pass always ends and no revision drifts further from its due date.
        for (int moves = 0; moves < policy.repairMoves() && repair.moveBest(); moves++) { }
        return repair.inOrder();
    }

    private boolean moveBest() {
        Move best = null;
        for (int i = 0; i < tasks.size(); i++) {
            PlannedTask task = tasks.get(i);
            if (task.type() != TaskType.REVISION || task.pinned() || !task.reasons().equals(List.of(ReasonCode.REVISION_DUE))) {
                continue;
            }
            for (int wait = 1; wait <= LONGEST_WAIT; wait++) {
                LocalDate to = task.date().plusDays(wait);
                LocalDate next = nextRevision.get(i);
                int target = load.getOrDefault(to, 0);
                int gain = load.get(task.date()) - target - task.minutes();
                // Strictly better, so the earliest day and the first task win a tie.
                if (!to.isAfter(input.to()) && (next == null || to.isBefore(next)) && gain >= policy.repairGain()
                        && target + task.minutes() <= (int) (input.minutesOn(to) * (1 - policy.spareShare()))
                        && (best == null || gain > best.gain())) {
                    best = new Move(i, to, gain);
                }
            }
        }
        if (best == null) {
            return false;
        }
        PlannedTask task = tasks.get(best.task());
        load.merge(task.date(), -task.minutes(), Integer::sum);
        load.merge(best.to(), task.minutes(), Integer::sum);
        int sequence = lastSequence.merge(best.to(), 1, (last, one) -> last + one);
        tasks.set(best.task(), new PlannedTask(best.to(), sequence, task.type(), task.topicId(), task.questionId(),
                task.minutes(), false, List.of(ReasonCode.REVISION_DUE, ReasonCode.EVENS_OUT_DAYS), task.score()));
        return true;
    }

    /** In date order, with the tasks of each day numbered from 0 again. */
    private List<PlannedTask> inOrder() {
        Map<LocalDate, Integer> next = new TreeMap<>();
        return tasks.stream()
                .sorted(Comparator.comparing(PlannedTask::date).thenComparing(PlannedTask::sequence))
                .map(task -> new PlannedTask(task.date(), next.merge(task.date(), 1, Integer::sum) - 1, task.type(),
                        task.topicId(), task.questionId(), task.minutes(), task.pinned(), task.reasons(), task.score()))
                .toList();
    }
}
