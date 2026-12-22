package com.preppilot.revision.api;

import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.revision.application.RevisionService;
import com.preppilot.revision.domain.Recall;
import com.preppilot.revision.domain.RevisionItem;
import com.preppilot.revision.domain.RevisionStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RevisionController {
    public record RecallRequest(@NotNull(message = "Say how well you remembered it.") Recall recall) {}

    public record MoveRequest(@NotNull(message = "Choose a day.") LocalDate dueOn,
            @NotBlank(message = "Say why you are moving it.")
            @Size(max = 200, message = "Keep the reason under 200 characters.") String reason) {}

    public record RevisionResponse(UUID id, String questionId, String questionTitle, Difficulty difficulty,
            int reviewMinutes, LocalDate dueOn, int intervalDays, RevisionStatus status, Recall result,
            Instant closedAt) {}

    /** items holds every open review; the client compares dueOn with today. */
    public record QueueResponse(LocalDate today, List<RevisionResponse> items) {}

    private static final int HISTORY = 50;

    private final RevisionService revisions;
    private final CatalogService catalog;

    public RevisionController(RevisionService revisions, CatalogService catalog) {
        this.revisions = revisions;
        this.catalog = catalog;
    }

    @GetMapping("/revision/due")
    QueueResponse due(@AuthenticationPrincipal AccountPrincipal me) {
        return new QueueResponse(revisions.today(me.getId()), respond(revisions.active(me.getId())));
    }

    /** The latest reviews. */
    @GetMapping("/revision/history")
    List<RevisionResponse> history(@AuthenticationPrincipal AccountPrincipal me) {
        return respond(revisions.done(me.getId()).stream().limit(HISTORY).toList());
    }

    /** Answers with the next review. */
    @PostMapping("/revision/{id}/complete")
    RevisionResponse complete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody RecallRequest body) {
        return respond(List.of(revisions.complete(me.getId(), id, body.recall()))).getFirst();
    }

    @PostMapping("/tasks/{id}/recall")
    RevisionResponse completeTask(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody RecallRequest body) {
        return respond(List.of(revisions.completeTask(me.getId(), id, body.recall()))).getFirst();
    }

    @PostMapping("/revision/{id}/reschedule")
    RevisionResponse move(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @Valid @RequestBody MoveRequest body) {
        return respond(List.of(revisions.move(me.getId(), id, body.dueOn(), body.reason().strip()))).getFirst();
    }

    private List<RevisionResponse> respond(List<RevisionItem> list) {
        Map<String, QuestionContent> questions = catalog.questionsById(
                        list.stream().map(RevisionItem::getQuestionId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(Question::getId, Question::content));
        return list.stream().map(item -> {
            QuestionContent question = questions.get(item.getQuestionId());
            return new RevisionResponse(item.getId(), item.getQuestionId(), question.title(), question.difficulty(),
                    question.reviewMinutes(), item.getDueOn(), item.getIntervalDays(), item.getStatus(),
                    item.getResult(), item.getClosedAt());
        }).toList();
    }
}
