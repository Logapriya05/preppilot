package com.preppilot.performance.api;

import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Question;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.performance.application.AttemptService;
import com.preppilot.performance.domain.AttemptDetails;
import com.preppilot.performance.domain.Mistake;
import com.preppilot.performance.domain.Outcome;
import com.preppilot.performance.domain.QuestionAttempt;
import com.preppilot.shared.api.PageResponse;
import com.preppilot.shared.api.Repeats;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AttemptController {
    /** taskId may be left out; the open task for this question in the active plan is then finished, if there is one. */
    public record AttemptRequest(
            @NotNull(message = "Send a request ID.") UUID requestId,
            @NotBlank(message = "Choose a question.") @Size(max = 80) String questionId,
            UUID taskId,
            @NotNull(message = "Say how it went.") Outcome outcome,
            @Min(value = 1, message = "Enter at least a second.")
            @Max(value = 21_600, message = "Enter at most 6 hours.") Integer elapsedSeconds,
            @Min(0) @Max(20) int hintsUsed,
            @Min(1) @Max(5) Integer confidence,
            Mistake mistake,
            @Size(max = 1000, message = "Keep the note under 1,000 characters.") String note,
            Instant startedAt,
            Boolean solutionSeen) {}

    public record AttemptResponse(UUID id, String questionId, String questionTitle, UUID taskId, Outcome outcome,
            Integer elapsedSeconds, int hintsUsed, Integer confidence, String language, Mistake mistake, String note,
            Instant startedAt, Instant attemptedAt, boolean solutionSeen, boolean inTest) {}

    private final AttemptService attempts;
    private final CatalogService catalog;

    public AttemptController(AttemptService attempts, CatalogService catalog) {
        this.attempts = attempts;
        this.catalog = catalog;
    }

    @PostMapping("/attempts")
    @ResponseStatus(HttpStatus.CREATED)
    AttemptResponse record(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody AttemptRequest body) {
        String note = body.note() == null || body.note().isBlank() ? null : body.note().strip();
        AttemptDetails details = new AttemptDetails(body.outcome(), body.elapsedSeconds(), body.hintsUsed(),
                body.confidence(), body.mistake(), note, body.startedAt(), Boolean.TRUE.equals(body.solutionSeen()));
        return respond(List.of(Repeats.onceMore(() -> attempts.record(
                me.getId(), body.requestId(), body.questionId(), body.taskId(), details)))).getFirst();
    }

    @GetMapping("/attempts")
    PageResponse<AttemptResponse> recent(@AuthenticationPrincipal AccountPrincipal me,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var found = attempts.recent(me.getId(), page, size);
        return new PageResponse<>(respond(found.getContent()), found.getNumber(), found.getSize(),
                found.getTotalElements(), found.getTotalPages());
    }

    @GetMapping("/questions/{id}/attempts")
    List<AttemptResponse> ofQuestion(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String id) {
        return respond(attempts.ofQuestion(me.getId(), id));
    }

    private List<AttemptResponse> respond(List<QuestionAttempt> list) {
        Map<String, String> titles = catalog.questionsById(
                        list.stream().map(QuestionAttempt::getQuestionId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Question::getId, question -> question.content().title()));
        return list.stream().map(attempt -> new AttemptResponse(attempt.getId(), attempt.getQuestionId(),
                titles.get(attempt.getQuestionId()), attempt.getTaskId(), attempt.getOutcome(),
                attempt.getElapsedSeconds(), attempt.getHintsUsed(), attempt.getConfidence(), attempt.getLanguage(),
                attempt.getMistake(), attempt.getNote(), attempt.getStartedAt(),
                attempt.getAttemptedAt(), attempt.isSolutionSeen(), attempt.getAssessmentId() != null)).toList();
    }
}
