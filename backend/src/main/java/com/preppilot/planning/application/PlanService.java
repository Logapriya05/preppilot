package com.preppilot.planning.application;

import com.preppilot.planning.domain.Plan;
import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.planning.domain.PlanStatus;
import com.preppilot.planning.domain.PlanVersion;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.planning.domain.SchedulingDecision;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.planning.domain.Trigger;
import com.preppilot.planning.domain.VersionStatus;
import com.preppilot.planning.infrastructure.PlanRepository;
import com.preppilot.planning.infrastructure.PlanVersionRepository;
import com.preppilot.planning.infrastructure.ScheduledTaskRepository;
import com.preppilot.planning.infrastructure.SchedulingDecisionRepository;
import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.algorithm.Scheduler;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.Schedule;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates and reads plans. Every method takes the signed-in user's ID and finds only their plans. */
@Service
@Transactional(readOnly = true)
public class PlanService {
    public record ActivePlan(Plan plan, PlanVersion version) {}

    public record TaskWithReasons(ScheduledTask task, SchedulingDecision decision) {}

    private final PlanRepository plans;
    private final PlanVersionRepository versions;
    private final ScheduledTaskRepository tasks;
    private final SchedulingDecisionRepository decisions;
    private final PlanningInputs inputs;
    private final Clock clock;
    private final Scheduler scheduler = new Scheduler(Policy.V1);

    public PlanService(PlanRepository plans, PlanVersionRepository versions, ScheduledTaskRepository tasks,
            SchedulingDecisionRepository decisions, PlanningInputs inputs, Clock clock) {
        this.plans = plans;
        this.versions = versions;
        this.tasks = tasks;
        this.decisions = decisions;
        this.inputs = inputs;
        this.clock = clock;
    }

    /** Works out a plan without saving anything. */
    public Schedule preview(UUID userId) {
        return scheduler.plan(inputs.forNewPlan(userId).input());
    }

    @Transactional
    public ActivePlan create(UUID userId, boolean acceptTradeoffs, boolean replaceCurrent) {
        Optional<Plan> current = plans.findByUserIdAndStatus(userId, PlanStatus.ACTIVE);
        if (current.isPresent()) {
            if (!replaceCurrent) {
                throw new ApiException(HttpStatus.CONFLICT, "PLAN_EXISTS", "You already have an active plan.");
            }
            current.get().archive();
            // Written now, so the database never sees two active plans.
            plans.flush();
        }
        PlanSnapshot snapshot = inputs.forNewPlan(userId);
        Schedule schedule = scheduler.plan(snapshot.input());
        if (schedule.feasibility() == Feasibility.INFEASIBLE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "PLAN_INFEASIBLE",
                    "The required work does not fit your time. Add hours, move the date or mark topics as done.");
        }
        if (schedule.feasibility() == Feasibility.FEASIBLE_WITH_TRADEOFFS && !acceptTradeoffs) {
            throw new ApiException(HttpStatus.CONFLICT, "TRADEOFFS_NOT_ACCEPTED",
                    "This plan leaves something out. Review it before you start.");
        }
        Plan plan = plans.saveAndFlush(new Plan(userId, clock.instant()));
        PlanVersion version = versions.saveAndFlush(new PlanVersion(plan, null, Trigger.INITIAL, snapshot, schedule,
                snapshot.input().from(), userId, clock.instant()));
        saveTasks(version, schedule.tasks());
        return new ActivePlan(plan, version);
    }

    private void saveTasks(PlanVersion version, List<PlannedTask> planned) {
        List<ScheduledTask> rows = new ArrayList<>();
        List<SchedulingDecision> reasons = new ArrayList<>();
        for (PlannedTask task : planned) {
            ScheduledTask row = new ScheduledTask(version.getId(), task);
            rows.add(row);
            reasons.add(new SchedulingDecision(row.getId(), task.reasons(), task.score()));
        }
        tasks.saveAllAndFlush(rows);
        decisions.saveAll(reasons);
    }

    public Optional<ActivePlan> active(UUID userId) {
        return plans.findByUserIdAndStatus(userId, PlanStatus.ACTIVE).map(plan -> new ActivePlan(plan,
                versions.findByPlanIdAndStatus(plan.getId(), VersionStatus.ACTIVE).orElseThrow()));
    }

    public List<PlanVersion> versions(UUID userId, UUID planId) {
        requireOwned(userId, planId);
        return versions.findByPlanIdOrderByVersionNumberDesc(planId);
    }

    /** The tasks of one version, or of the active one when no number is given. */
    public List<TaskWithReasons> tasks(UUID userId, UUID planId, Integer versionNumber) {
        requireOwned(userId, planId);
        PlanVersion version = (versionNumber == null
                        ? versions.findByPlanIdAndStatus(planId, VersionStatus.ACTIVE)
                        : versions.findByPlanIdAndVersionNumber(planId, versionNumber))
                .orElseThrow(() -> notFound("That version does not exist."));
        List<ScheduledTask> found = tasks.findByPlanVersionIdOrderByDateAscSequenceAsc(version.getId());
        Map<UUID, SchedulingDecision> reasons =
                decisions.findAllById(found.stream().map(ScheduledTask::getId).toList()).stream()
                        .collect(Collectors.toMap(SchedulingDecision::getId, Function.identity()));
        return found.stream().map(task -> new TaskWithReasons(task, reasons.get(task.getId()))).toList();
    }

    @Transactional
    public TaskWithReasons setStatus(UUID userId, UUID taskId, TaskStatus status) {
        ScheduledTask task = requireEditable(userId, taskId);
        task.moveTo(status, clock.instant());
        return withReasons(task);
    }

    @Transactional
    public TaskWithReasons setPinned(UUID userId, UUID taskId, boolean pinned) {
        ScheduledTask task = requireEditable(userId, taskId);
        if (pinned && task.getStatus() != TaskStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "TASK_NOT_PENDING", "Only an open task can be pinned.");
        }
        task.setPinned(pinned);
        return withReasons(task);
    }

    private TaskWithReasons withReasons(ScheduledTask task) {
        return new TaskWithReasons(task, decisions.findById(task.getId()).orElseThrow());
    }

    private void requireOwned(UUID userId, UUID planId) {
        plans.findByIdAndUserId(planId, userId).orElseThrow(() -> notFound("That plan does not exist."));
    }

    private ScheduledTask requireEditable(UUID userId, UUID taskId) {
        return tasks.findEditable(taskId, userId)
                .orElseThrow(() -> notFound("That task is not in your current plan."));
    }

    private static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
