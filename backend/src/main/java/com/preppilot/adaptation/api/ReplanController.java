package com.preppilot.adaptation.api;

import com.preppilot.adaptation.application.ReplanService;
import com.preppilot.adaptation.domain.Change;
import com.preppilot.adaptation.domain.Change.Kind;
import com.preppilot.adaptation.domain.Change.Reason;
import com.preppilot.adaptation.domain.Proposal;
import com.preppilot.adaptation.domain.ProposalStatus;
import com.preppilot.adaptation.domain.Summary;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Question;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.planning.api.PlanController;
import com.preppilot.planning.api.PlanResponses.PlanResponse;
import com.preppilot.planning.domain.Trigger;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.Finding;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.shared.api.Repeats;
import com.preppilot.shared.security.Limit;
import com.preppilot.shared.security.RateLimiter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/plans/{planId}")
public class ReplanController {
    /** version is the plan version the candidate is looking at. */
    public record PreviewRequest(@NotNull(message = "Send a request ID.") UUID requestId, @Min(1) int version) {}

    public record DecisionRequest(@NotNull(message = "Choose an update.") UUID proposalId) {}

    /** trigger is null when there is no reason to update the plan. */
    public record SuggestionResponse(Trigger trigger) {}

    public record ChangeResponse(Kind kind, TaskType type, String topicName, String questionTitle, LocalDate from,
            LocalDate to, int minutes, Reason reason) {}

    /** The topic lists in the summary hold names here. */
    public record ProposalResponse(UUID id, ProposalStatus status, Trigger trigger, Feasibility feasibility,
            List<Finding> findings, Summary summary, List<ChangeResponse> changes, Instant decidedAt) {}

    private final ReplanService replans;
    private final PlanController plans;
    private final CatalogService catalog;
    private final RateLimiter limiter;

    public ReplanController(ReplanService replans, PlanController plans, CatalogService catalog, RateLimiter limiter) {
        this.replans = replans;
        this.plans = plans;
        this.catalog = catalog;
        this.limiter = limiter;
    }

    @GetMapping("/replan/suggestion")
    SuggestionResponse suggestion(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID planId) {
        return new SuggestionResponse(replans.suggestion(me.getId(), planId).orElse(null));
    }

    @PostMapping("/replan/preview")
    ProposalResponse preview(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID planId,
            @Valid @RequestBody PreviewRequest body) {
        limiter.check(Limit.PLANNING_BY_ACCOUNT, me.getId().toString());
        return respond(List.of(Repeats.onceMore(
                () -> replans.preview(me.getId(), planId, body.requestId(), body.version())))).getFirst();
    }

    @PostMapping("/replan/accept")
    PlanResponse accept(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID planId,
            @Valid @RequestBody DecisionRequest body) {
        return plans.respond(replans.accept(me.getId(), planId, body.proposalId()));
    }

    @PostMapping("/replan/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reject(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID planId,
            @Valid @RequestBody DecisionRequest body) {
        replans.reject(me.getId(), planId, body.proposalId());
    }

    /** Every update that was accepted, the newest first. */
    @GetMapping("/changes")
    List<ProposalResponse> changes(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID planId) {
        return respond(replans.accepted(me.getId(), planId));
    }

    private List<ProposalResponse> respond(List<Proposal> list) {
        Map<String, String> topics = catalog.topicNames();
        Map<String, String> titles = catalog.questionsById(list.stream()
                        .flatMap(proposal -> proposal.getChanges().stream()).map(Change::questionId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Question::getId, question -> question.content().title()));
        return list.stream().map(proposal -> {
            Summary summary = proposal.getSummary();
            return new ProposalResponse(proposal.getId(), proposal.getStatus(), proposal.getTrigger(),
                    proposal.getFeasibility(), proposal.getFindings(),
                    new Summary(summary.kept(), summary.moved(), summary.added(), summary.removed(), summary.missed(),
                            summary.deadlineBefore(), summary.deadline(), summary.weekMinutesBefore(),
                            summary.weekMinutes(), summary.weakerTopics().stream().map(topics::get).toList(),
                            summary.strongerTopics().stream().map(topics::get).toList()),
                    proposal.getChanges().stream().map(change -> new ChangeResponse(change.kind(), change.type(),
                            change.topicId() == null ? null : topics.get(change.topicId()),
                            change.questionId() == null ? null : titles.get(change.questionId()), change.from(),
                            change.to(), change.minutes(), change.reason())).toList(),
                    proposal.getDecidedAt());
        }).toList();
    }
}
