package com.preppilot.planning.application;

import com.preppilot.planning.domain.Plan;
import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.planning.domain.PlanStatus;
import com.preppilot.planning.domain.PlanVersion;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.planning.domain.SchedulingDecision;
import com.preppilot.planning.domain.SkipReason;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.planning.domain.Trigger;
import com.preppilot.planning.domain.VersionStatus;
import com.preppilot.planning.infrastructure.PlanRepository;
import com.preppilot.planning.infrastructure.PlanVersionRepository;
import com.preppilot.planning.infrastructure.ScheduledTaskRepository;
import com.preppilot.planning.infrastructure.SchedulingDecisionRepository;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.Schedule;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.shared.audit.AuditAction;
import com.preppilot.shared.audit.AuditLog;
import com.preppilot.shared.error.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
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
    private final PlanningEngine engine;
    private final AuditLog audit;
    private final Clock clock;

    public PlanService(PlanRepository plans, PlanVersionRepository versions, ScheduledTaskRepository tasks,
            SchedulingDecisionRepository decisions, PlanningEngine engine, AuditLog audit,
            Clock clock) {
        this.plans = plans;
        this.versions = versions;
        this.tasks = tasks;
        this.decisions = decisions;
        this.engine = engine;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public ActivePlan create(UUID userId, PlanSnapshot snapshot, boolean acceptTradeoffs, boolean replaceCurrent) {
        Optional<Plan> current = plans.findByUserIdAndStatus(userId, PlanStatus.ACTIVE);
        if (current.isPresent()) {
            if (!replaceCurrent) {
                throw new ApiException(HttpStatus.CONFLICT, "PLAN_EXISTS", "You already have an active plan.");
            }
            current.get().archive();
            // Written now, so the database never sees two active plans.
            plans.flush();
        }
        Schedule schedule = engine.plan(snapshot.input());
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
        saveTasks(version, schedule.tasks(), Map.of());
        audit.record(userId, AuditAction.PLAN_CREATED, version.getId());
        return new ActivePlan(plan, version);
    }

    /**
     * Replaces the active version. Finished and skipped tasks are carried over unchanged, so each version shows the
     * whole plan. The caller must hold the plan's lock.
     */
    @Transactional
    public ActivePlan activateUpdate(ActivePlan active, Trigger trigger, PlanSnapshot snapshot, Schedule schedule) {
        PlanVersion old = active.version();
        old.supersede();
        // Written now, so the database never sees two active versions.
        versions.flush();
        PlanVersion version = versions.saveAndFlush(new PlanVersion(active.plan(), old, trigger, snapshot, schedule,
                old.getStartsOn(), active.plan().getUserId(), clock.instant()));
        List<ScheduledTask> closed = tasks.findByPlanVersionIdOrderByDateAscSequenceAsc(old.getId()).stream()
                .filter(task -> task.getStatus() != TaskStatus.PENDING).toList();
        Map<UUID, SchedulingDecision> why = decisions.findAllById(closed.stream().map(ScheduledTask::getId).toList())
                .stream().collect(Collectors.toMap(SchedulingDecision::getId, Function.identity()));
        Map<LocalDate, Integer> before = new HashMap<>();
        List<ScheduledTask> copies = new ArrayList<>();
        List<SchedulingDecision> reasons = new ArrayList<>();
        for (ScheduledTask task : closed) {
            ScheduledTask copy = task.copyInto(version.getId());
            copies.add(copy);
            before.merge(task.getDate(), task.getSequence() + 1, Math::max);
            SchedulingDecision decision = why.get(task.getId());
            reasons.add(new SchedulingDecision(copy.getId(), decision.getReasonCodes(), decision.getScoreComponents()));
        }
        tasks.saveAllAndFlush(copies);
        decisions.saveAll(reasons);
        saveTasks(version, schedule.tasks(), before);
        audit.record(active.plan().getUserId(), AuditAction.PLAN_UPDATED, version.getId());
        return new ActivePlan(active.plan(), version);
    }

    /** Holds the plan until the transaction ends, so nothing else can change it. */
    @Transactional
    public void lock(UUID userId, UUID planId) {
        plans.lock(planId, userId).orElseThrow(() -> notFound("That plan does not exist."));
    }

    private void saveTasks(PlanVersion version, List<PlannedTask> planned, Map<LocalDate, Integer> before) {
        List<ScheduledTask> rows = new ArrayList<>();
        List<SchedulingDecision> reasons = new ArrayList<>();
        for (PlannedTask task : planned) {
            ScheduledTask row = new ScheduledTask(version.getId(), task, before.getOrDefault(task.date(), 0));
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
    public TaskWithReasons setStatus(UUID userId, UUID taskId, TaskStatus status, SkipReason reason) {
        plans.lockActive(userId);
        ScheduledTask task = requireEditable(userId, taskId);
        if (status == TaskStatus.DONE && task.getQuestionId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "RESULT_NEEDED", "Say how it went to finish this task.");
        }
        if (task.getStatus() == TaskStatus.DONE && task.getQuestionId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "RESULT_RECORDED",
                    "This task has a result. To correct it, record the question again.");
        }
        if (reason != null && status != TaskStatus.SKIPPED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "REASON_NOT_NEEDED", "Only a skipped task has a reason.");
        }
        task.moveTo(status, clock.instant());
        task.setSkipReason(reason);
        return withReasons(task);
    }

    /**
     * Finishes the task a result belongs to: the given one, or else the earliest open one of this type for the
     * question. Returns its ID, or empty if the result belongs to no task.
     */
    @Transactional
    public Optional<UUID> finish(UUID userId, UUID taskId, TaskType type, String questionId) {
        plans.lockActive(userId);
        Optional<ScheduledTask> task;
        if (taskId != null) {
            task = Optional.of(requireEditable(userId, taskId));
            if (!questionId.equals(task.get().getQuestionId())) {
                throw new ApiException(HttpStatus.CONFLICT, "WRONG_QUESTION", "That task is for another question.");
            }
        } else {
            task = activeTasks(userId).stream()
                    .filter(open -> open.getStatus() == TaskStatus.PENDING && open.getType() == type
                            && questionId.equals(open.getQuestionId()))
                    .findFirst();
        }
        task.ifPresent(found -> found.moveTo(TaskStatus.DONE, clock.instant()));
        return task.map(ScheduledTask::getId);
    }

    /** Finishes a planned test if it is still open in the current plan. An update may have moved or dropped it. */
    @Transactional
    public void finishTest(UUID userId, UUID taskId) {
        plans.lockActive(userId);
        tasks.findEditable(taskId, userId).filter(task -> task.getStatus() == TaskStatus.PENDING)
                .ifPresent(task -> task.moveTo(TaskStatus.DONE, clock.instant()));
    }

    /** The tasks of the active plan in date order, or none without a plan. */
    public List<ScheduledTask> activeTasks(UUID userId) {
        return active(userId)
                .map(active -> tasks.findByPlanVersionIdOrderByDateAscSequenceAsc(active.version().getId()))
                .orElse(List.of());
    }

    @Transactional
    public TaskWithReasons setPinned(UUID userId, UUID taskId, boolean pinned) {
        plans.lockActive(userId);
        ScheduledTask task = requireEditable(userId, taskId);
        if (pinned && task.getStatus() != TaskStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "TASK_NOT_PENDING", "Only an open task can be pinned.");
        }
        task.setPinned(pinned);
        return withReasons(task);
    }

    /** One task of the active plan. */
    public TaskWithReasons task(UUID userId, UUID taskId) {
        return withReasons(requireEditable(userId, taskId));
    }

    private TaskWithReasons withReasons(ScheduledTask task) {
        return new TaskWithReasons(task, decisions.findById(task.getId()).orElseThrow());
    }

    private void requireOwned(UUID userId, UUID planId) {
        plans.findByIdAndUserId(planId, userId).orElseThrow(() -> notFound("That plan does not exist."));
    }

    public ScheduledTask requireEditable(UUID userId, UUID taskId) {
        return tasks.findEditable(taskId, userId)
                .orElseThrow(() -> notFound("That task is not in your current plan."));
    }

    private static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
