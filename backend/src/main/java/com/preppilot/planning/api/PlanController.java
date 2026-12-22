package com.preppilot.planning.api;

import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.planning.api.PlanResponses.FeasibilityResponse;
import com.preppilot.planning.api.PlanResponses.PlanResponse;
import com.preppilot.planning.api.PlanResponses.TaskResponse;
import com.preppilot.planning.api.PlanResponses.VersionResponse;
import com.preppilot.planning.application.PlanService;
import com.preppilot.planning.application.PlanService.ActivePlan;
import com.preppilot.planning.application.PlanService.TaskWithReasons;
import com.preppilot.planning.application.PlanningEngine;
import com.preppilot.planning.application.StartingPoint;
import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.planning.domain.ScheduledTask;
import com.preppilot.planning.domain.SkipReason;
import com.preppilot.planning.domain.TaskStatus;
import com.preppilot.shared.error.ApiException;
import com.preppilot.shared.security.Limit;
import com.preppilot.shared.security.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PlanController {
    public record CreatePlanRequest(boolean acceptTradeoffs, boolean replaceCurrent) {}

    public record StatusRequest(@NotNull(message = "Choose a status.") TaskStatus status, SkipReason reason) {}

    public record PinRequest(@NotNull(message = "Say whether to pin the task.") Boolean pinned) {}

    private final PlanService plans;
    private final StartingPoint start;
    private final PlanningEngine engine;
    private final CatalogService catalog;
    private final RateLimiter limiter;
    private final Clock clock;

    public PlanController(PlanService plans, StartingPoint start, PlanningEngine engine, CatalogService catalog,
            RateLimiter limiter, Clock clock) {
        this.plans = plans;
        this.start = start;
        this.engine = engine;
        this.catalog = catalog;
        this.limiter = limiter;
        this.clock = clock;
    }

    @PostMapping("/plans/feasibility")
    FeasibilityResponse feasibility(@AuthenticationPrincipal AccountPrincipal me) {
        limiter.check(Limit.PLANNING_BY_ACCOUNT, me.getId().toString());
        return respond(start.forNewPlan(me.getId()));
    }

    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.CREATED)
    PlanResponse create(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody CreatePlanRequest body) {
        limiter.check(Limit.PLANNING_BY_ACCOUNT, me.getId().toString());
        return respond(plans.create(me.getId(), start.forNewPlan(me.getId()), body.acceptTradeoffs(),
                body.replaceCurrent()));
    }

    @GetMapping("/plans/active")
    PlanResponse active(@AuthenticationPrincipal AccountPrincipal me) {
        return respond(plans.active(me.getId()).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NO_ACTIVE_PLAN", "You have no plan yet.")));
    }

    @GetMapping("/plans/{id}/versions")
    List<VersionResponse> versions(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return plans.versions(me.getId(), id).stream().map(VersionResponse::from).toList();
    }

    @GetMapping("/plans/{id}/tasks")
    List<TaskResponse> tasks(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @RequestParam(required = false) Integer version) {
        return respond(plans.tasks(me.getId(), id, version));
    }

    @PatchMapping("/tasks/{id}/status")
    TaskResponse setStatus(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody StatusRequest body) {
        return respond(List.of(plans.setStatus(me.getId(), id, body.status(), body.reason()))).getFirst();
    }

    @PostMapping("/tasks/{id}/pin")
    TaskResponse pin(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody PinRequest body) {
        return respond(List.of(plans.setPinned(me.getId(), id, body.pinned()))).getFirst();
    }

    private FeasibilityResponse respond(PlanSnapshot snapshot) {
        return FeasibilityResponse.from(snapshot, engine.plan(snapshot.input()));
    }

    public PlanResponse respond(ActivePlan active) {
        var snapshot = active.version().getInputSnapshot();
        return new PlanResponse(active.plan().getId(), snapshot.targetRole(), snapshot.timezone(),
                LocalDate.now(clock.withZone(ZoneId.of(snapshot.timezone()))), VersionResponse.from(active.version()));
    }

    private List<TaskResponse> respond(List<TaskWithReasons> tasks) {
        Map<String, String> topics = catalog.topicNames();
        Map<String, QuestionContent> questions = catalog.questionsById(tasks.stream()
                        .map(entry -> entry.task().getQuestionId()).filter(Objects::nonNull).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Question::getId, Question::content));
        return tasks.stream().map(entry -> {
            ScheduledTask task = entry.task();
            QuestionContent question = task.getQuestionId() == null ? null : questions.get(task.getQuestionId());
            return new TaskResponse(task.getId(), task.getDate(), task.getSequence(), task.getType(),
                    task.getTopicId(), task.getTopicId() == null ? null : topics.get(task.getTopicId()),
                    task.getQuestionId(), question == null ? null : question.title(),
                    question == null ? null : question.difficulty(), task.getEstimatedMinutes(), task.getStatus(),
                    task.getSkipReason(), task.isPinned(), entry.decision().getReasonCodes(),
                    entry.decision().getScoreComponents());
        }).toList();
    }
}
