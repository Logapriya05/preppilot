package com.preppilot.catalog.api;

import com.preppilot.catalog.application.CatalogAdminService;
import com.preppilot.catalog.application.CatalogAdminService.NewQuestion;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.application.CatalogService.QuestionFilter;
import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.QuestionStatus;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.shared.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class CatalogAdminController {
    private static final String ID = "[a-z0-9]+(-[a-z0-9]+)*";
    private static final String ID_MESSAGE = "Use lower-case words joined by hyphens.";

    public record CreateTopicRequest(
            @NotNull @Size(max = 60) @Pattern(regexp = ID, message = ID_MESSAGE) String id,
            @NotNull @Valid TopicRequest topic) {}

    public record CreateQuestionRequest(
            @NotNull @Size(max = 80) @Pattern(regexp = ID, message = ID_MESSAGE) String id,
            @NotNull @Valid QuestionRequest question) {
        NewQuestion toNew() {
            return new NewQuestion(id, question.toContent(), question.status());
        }
    }

    public record ImportRequest(
            @NotEmpty @Size(max = 200, message = "Import at most 200 questions at once.")
            List<@NotNull @Valid CreateQuestionRequest> questions) {}

    public record ImportResponse(int imported) {}

    public record PrerequisitesRequest(@NotNull Set<@NotNull String> topicIds) {}

    private final CatalogAdminService admin;
    private final CatalogService catalog;

    public CatalogAdminController(CatalogAdminService admin, CatalogService catalog) {
        this.admin = admin;
        this.catalog = catalog;
    }

    /** Every topic, including those that are switched off. */
    @GetMapping("/topics")
    List<TopicResponse> topics() {
        return catalog.allTopics().stream().map(TopicResponse::from).toList();
    }

    @PostMapping("/topics")
    @ResponseStatus(HttpStatus.CREATED)
    TopicResponse createTopic(@AuthenticationPrincipal AccountPrincipal me,
            @Valid @RequestBody CreateTopicRequest body) {
        return TopicResponse.from(admin.createTopic(body.id(), body.topic().toDetails(), me.getId()));
    }

    @PutMapping("/topics/{id}")
    TopicResponse updateTopic(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String id,
            @Valid @RequestBody TopicRequest body) {
        return TopicResponse.from(admin.updateTopic(id, body.toDetails(), me.getId()));
    }

    @PutMapping("/topics/{id}/prerequisites")
    TopicResponse setPrerequisites(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String id,
            @Valid @RequestBody PrerequisitesRequest body) {
        return TopicResponse.from(admin.setPrerequisites(id, body.topicIds(), me.getId()));
    }

    @GetMapping("/questions")
    PageResponse<AdminQuestionSummary> questions(
            @RequestParam(required = false) QuestionStatus status,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) Difficulty difficulty,
            @RequestParam(required = false) @Size(max = 100) String search,
            @RequestParam(required = false) LocalDate checkedBefore,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(
                catalog.questions(new QuestionFilter(status, topic, difficulty, null, search, checkedBefore), page, size),
                AdminQuestionSummary::from);
    }

    /** In any status, unlike the address candidates use. */
    @GetMapping("/questions/{id}")
    QuestionDetail question(@PathVariable String id) {
        return QuestionDetail.from(catalog.question(id));
    }

    @PostMapping("/questions")
    @ResponseStatus(HttpStatus.CREATED)
    QuestionDetail createQuestion(@AuthenticationPrincipal AccountPrincipal me,
            @Valid @RequestBody CreateQuestionRequest body) {
        return QuestionDetail.from(admin.createQuestion(body.toNew(), me.getId()));
    }

    /** With the version the editor started from, a change someone else saved meanwhile is not overwritten. */
    @PutMapping("/questions/{id}")
    QuestionDetail updateQuestion(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String id,
            @RequestParam(required = false) Integer version, @Valid @RequestBody QuestionRequest body) {
        return QuestionDetail.from(admin.updateQuestion(id, version, body.toContent(), body.status(), me.getId()));
    }

    @PostMapping("/questions/{id}/archive")
    QuestionDetail archive(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String id) {
        return QuestionDetail.from(admin.archive(id, me.getId()));
    }

    @PostMapping("/questions/import")
    @ResponseStatus(HttpStatus.CREATED)
    ImportResponse importQuestions(@AuthenticationPrincipal AccountPrincipal me,
            @Valid @RequestBody ImportRequest body) {
        return new ImportResponse(admin.importQuestions(
                body.questions().stream().map(CreateQuestionRequest::toNew).toList(), me.getId()));
    }
}
