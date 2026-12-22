package com.preppilot.adaptation.application;

import com.preppilot.adaptation.domain.Change;
import com.preppilot.adaptation.domain.Proposal;
import com.preppilot.adaptation.domain.ProposalStatus;
import com.preppilot.adaptation.domain.Summary;
import com.preppilot.adaptation.infrastructure.ProposalRepository;
import com.preppilot.performance.application.MasteryService;
import com.preppilot.performance.domain.Confidence;
import com.preppilot.performance.domain.MasteryModel.Estimate;
import com.preppilot.planning.application.PlanService;
import com.preppilot.planning.application.PlanService.ActivePlan;
import com.preppilot.planning.application.PlanningEngine;
import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.planning.domain.PlanVersion;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.planning.domain.Trigger;
import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.Schedule;
import com.preppilot.scheduler.model.TopicInput;
import com.preppilot.shared.error.ApiException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Proposes changes to a plan and applies the ones the candidate accepts. A preview never changes the plan. Accepting
 * holds the plan's lock, so two accepted updates, or an update and a finished task, cannot overwrite each other.
 */
@Service
@Transactional(readOnly = true)
public class ReplanService {
    /** Missed tasks before an update is suggested. */
    private static final int MANY_MISSED = 3;
    /** How much weaker than the plan assumed a topic must look. Small, because plans already assume little. */
    private static final double WEAKER_GAP = 0.1;
    private static final double STRONGER_GAP = 0.2;
    /** A topic must reach this score to count as going well, however little the plan assumed. */
    private static final int GOOD_SCORE = 60;

    private final PlanService plans;
    private final ReplanInputs inputs;
    private final MasteryService mastery;
    private final ProposalRepository proposals;
    private final PlanningEngine engine;
    private final MeterRegistry meters;
    private final Clock clock;

    public ReplanService(PlanService plans, ReplanInputs inputs, MasteryService mastery, ProposalRepository proposals,
            PlanningEngine engine, MeterRegistry meters, Clock clock) {
        this.plans = plans;
        this.inputs = inputs;
        this.mastery = mastery;
        this.proposals = proposals;
        this.engine = engine;
        this.meters = meters;
        this.clock = clock;
    }

    /** The main reason to update the plan now, if there is one the candidate has not already turned down. */
    public Optional<Trigger> suggestion(UUID userId, UUID planId) {
        PlanVersion current = requireActive(userId, planId).version();
        List<ScheduledTask> tasks = plans.activeTasks(userId);
        PlanSnapshot next;
        try {
            next = inputs.build(userId, tasks);
        } catch (ApiException ex) {
            // The interview date has passed, so there is nothing left to plan.
            return Optional.empty();
        }
        Trigger trigger = trigger(current, next.input(), tasks, mastery.estimates(userId));
        boolean declined = proposals.findFirstBySourceVersionIdAndStatusOrderByDecidedAtDesc(
                        current.getId(), ProposalStatus.REJECTED)
                .filter(proposal -> proposal.getTrigger() == trigger).isPresent();
        return trigger == Trigger.MANUAL_REPLAN || declined ? Optional.empty() : Optional.of(trigger);
    }

    /** Works out an update without touching the plan. The same request ID gives the same proposal. */
    @Transactional
    public Proposal preview(UUID userId, UUID planId, UUID requestId, int expectedVersion) {
        return timer("preview").record(() -> propose(userId, planId, requestId, expectedVersion));
    }

    private Proposal propose(UUID userId, UUID planId, UUID requestId, int expectedVersion) {
        ActivePlan active = requireActive(userId, planId);
        Optional<Proposal> earlier = proposals.findByPlanIdAndRequestId(planId, requestId);
        if (earlier.isPresent()) {
            return earlier.get();
        }
        PlanVersion current = active.version();
        if (current.getVersionNumber() != expectedVersion) {
            throw planChanged();
        }
        List<ScheduledTask> tasks = plans.activeTasks(userId);
        PlanSnapshot snapshot = inputs.build(userId, tasks);
        PlanningInput input = snapshot.input();
        Schedule schedule = engine.plan(input);
        Map<String, Estimate> estimates = mastery.estimates(userId);
        List<String> weaker = weaker(current, input, estimates);
        List<String> stronger = stronger(current, input, estimates);
        List<Change> changes = schedule.feasibility() == Feasibility.INFEASIBLE
                ? List.of() : new PlanDiff(input, weaker, stronger).compare(tasks, schedule.tasks());
        Summary summary = summary(current.getInputSnapshot().input(), input, tasks, changes, weaker, stronger);
        return proposals.saveAndFlush(new Proposal(userId, requestId, current,
                trigger(current, input, tasks, estimates), snapshot, schedule, summary, changes, clock.instant()));
    }

    /** Makes the proposed version the active one. Accepting the same proposal again changes nothing. */
    @Transactional
    public ActivePlan accept(UUID userId, UUID planId, UUID proposalId) {
        return timer("accept").record(() -> apply(userId, planId, proposalId));
    }

    private Timer timer(String step) {
        return Timer.builder("preppilot.replan").description("Time for one step of a plan update").tag("step", step)
                .publishPercentiles(0.5, 0.95).register(meters);
    }

    private ActivePlan apply(UUID userId, UUID planId, UUID proposalId) {
        plans.lock(userId, planId);
        ActivePlan active = requireActive(userId, planId);
        Proposal proposal = requireProposal(userId, planId, proposalId);
        if (proposal.getStatus() == ProposalStatus.ACCEPTED
                && proposal.getResultVersionId().equals(active.version().getId())) {
            return active;
        }
        if (proposal.getStatus() == ProposalStatus.REJECTED) {
            throw new ApiException(HttpStatus.CONFLICT, "PROPOSAL_CLOSED", "You already turned this update down.");
        }
        if (!proposal.getSourceVersionId().equals(active.version().getId())) {
            throw planChanged();
        }
        if (proposal.getFeasibility() == Feasibility.INFEASIBLE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "PLAN_INFEASIBLE",
                    "This update does not fit your time, so it can’t replace your plan.");
        }
        // Anything that would change the answer, such as a task finished in another tab, makes the preview outdated.
        PlanSnapshot now = inputs.build(userId, plans.activeTasks(userId));
        if (!now.equals(proposal.getInputSnapshot())
                || !Policy.CURRENT.version().equals(proposal.getAlgorithmVersion())) {
            throw new ApiException(HttpStatus.CONFLICT, "PREVIEW_OUTDATED",
                    "Something changed since this preview. Look at a new one before you accept.");
        }
        ActivePlan updated = plans.activateUpdate(active, proposal.getTrigger(), now, engine.plan(now.input()));
        proposal.accept(updated.version().getId(), clock.instant());
        return updated;
    }

    @Transactional
    public void reject(UUID userId, UUID planId, UUID proposalId) {
        plans.lock(userId, planId);
        Proposal proposal = requireProposal(userId, planId, proposalId);
        if (proposal.getStatus() == ProposalStatus.ACCEPTED) {
            throw new ApiException(HttpStatus.CONFLICT, "PROPOSAL_CLOSED", "This update is already in your plan.");
        }
        if (proposal.getStatus() == ProposalStatus.PROPOSED) {
            proposal.reject(clock.instant());
        }
    }

    /** Accepted updates, the newest first. */
    public List<Proposal> accepted(UUID userId, UUID planId) {
        plans.versions(userId, planId);
        return proposals.findByPlanIdAndStatusOrderByDecidedAtDesc(planId, ProposalStatus.ACCEPTED);
    }

    private static Trigger trigger(PlanVersion current, PlanningInput next, List<ScheduledTask> tasks,
            Map<String, Estimate> estimates) {
        PlanningInput before = current.getInputSnapshot().input();
        if (!before.to().equals(next.to())) {
            return Trigger.DEADLINE_CHANGED;
        }
        if (!before.week().equals(next.week()) || !later(before, next.from()).equals(later(next, next.from()))) {
            return Trigger.AVAILABILITY_CHANGED;
        }
        if (missed(tasks, next.from()) >= MANY_MISSED) {
            return Trigger.MISSED_TASKS;
        }
        if (!weaker(current, next, estimates).isEmpty()) {
            return Trigger.LOW_PERFORMANCE;
        }
        if (!stronger(current, next, estimates).isEmpty()) {
            return Trigger.HIGH_PERFORMANCE;
        }
        return Trigger.MANUAL_REPLAN;
    }

    private static List<String> weaker(PlanVersion current, PlanningInput next, Map<String, Estimate> estimates) {
        return shifted(current, next, estimates, (change, score) -> change >= WEAKER_GAP);
    }

    private static List<String> stronger(PlanVersion current, PlanningInput next, Map<String, Estimate> estimates) {
        return shifted(current, next, estimates, (change, score) -> -change >= STRONGER_GAP && score >= GOOD_SCORE);
    }

    /** Topics with enough results whose weakness differs from what the current version assumed. */
    private static List<String> shifted(PlanVersion current, PlanningInput next, Map<String, Estimate> estimates,
            BiPredicate<Double, Integer> matters) {
        Map<String, Double> before = current.getInputSnapshot().input().topics().stream()
                .collect(Collectors.toMap(TopicInput::id, TopicInput::weakness));
        return next.topics().stream()
                .filter(topic -> before.containsKey(topic.id()) && estimates.containsKey(topic.id())
                        && estimates.get(topic.id()).confidence() != Confidence.PROVISIONAL
                        && matters.test(topic.weakness() - before.get(topic.id()), estimates.get(topic.id()).score()))
                .map(TopicInput::id).toList();
    }

    private static Summary summary(PlanningInput before, PlanningInput next, List<ScheduledTask> tasks,
            List<Change> changes, List<String> weaker, List<String> stronger) {
        Map<Change.Kind, Long> counts =
                changes.stream().collect(Collectors.groupingBy(Change::kind, Collectors.counting()));
        int weekBefore = week(before);
        return new Summary(counts.getOrDefault(Change.Kind.KEPT, 0L).intValue(),
                counts.getOrDefault(Change.Kind.MOVED, 0L).intValue(),
                counts.getOrDefault(Change.Kind.ADDED, 0L).intValue(),
                counts.getOrDefault(Change.Kind.REMOVED, 0L).intValue(), missed(tasks, next.from()),
                before.to().equals(next.to()) ? null : before.to(), next.to(),
                weekBefore == week(next) ? null : weekBefore, week(next), weaker, stronger);
    }

    private static int missed(List<ScheduledTask> tasks, LocalDate today) {
        return (int) tasks.stream()
                .filter(task -> task.getStatus() == TaskStatus.PENDING && task.getDate().isBefore(today)).count();
    }

    private static int week(PlanningInput input) {
        return input.week().values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Dated exceptions after a day. Today's own entry also holds time already spent, so it is left out. */
    private static Map<LocalDate, Integer> later(PlanningInput input, LocalDate day) {
        return input.exceptions().entrySet().stream().filter(entry -> entry.getKey().isAfter(day))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private ActivePlan requireActive(UUID userId, UUID planId) {
        return plans.active(userId).filter(active -> active.plan().getId().equals(planId)).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That is not your current plan."));
    }

    private Proposal requireProposal(UUID userId, UUID planId, UUID proposalId) {
        return proposals.findByIdAndPlanIdAndUserId(proposalId, planId, userId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "That update does not exist."));
    }

    private static ApiException planChanged() {
        return new ApiException(HttpStatus.CONFLICT, "PLAN_CHANGED",
                "Your plan has changed since this page was opened. Reload and try again.");
    }
}
