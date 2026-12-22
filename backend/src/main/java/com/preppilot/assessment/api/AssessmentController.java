package com.preppilot.assessment.api;

import com.preppilot.assessment.application.AssessmentService;
import com.preppilot.assessment.domain.Assessment;
import com.preppilot.assessment.domain.AssessmentItem;
import com.preppilot.assessment.domain.AssessmentStatus;
import com.preppilot.assessment.domain.AssessmentType;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.shared.error.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assessments")
public class AssessmentController {
    /** Leave out topicId for a mixed test. taskId is the planned test this one finishes, if any. */
    public record StartRequest(
            @NotNull(message = "Send a request ID.") UUID requestId,
            @Size(max = 60) String topicId,
            @NotNull(message = "Choose a length.")
            @Min(value = 15, message = "Choose at least 15 minutes.")
            @Max(value = 180, message = "Choose at most 3 hours.") Integer minutes,
            UUID taskId) {}

    public record AnswerRequest(
            @NotNull(message = "Say whether you solved it.") Boolean solved,
            @NotNull @Min(1) @Max(21_600) Integer elapsedSeconds,
            @Min(1) @Max(5) Integer confidence) {}

    /** Shows no topic, pattern or hints, because they would give the approach away. */
    public record ItemResponse(int position, String questionId, String title, String statement, Difficulty difficulty,
            int estimatedMinutes, Boolean solved, Integer elapsedSeconds, Integer confidence) {}

    /** secondsLeft comes from the server's clock, so a wrong clock on the device does not matter. */
    public record AssessmentResponse(UUID id, AssessmentType type, String topicName, AssessmentStatus status,
            int minutes, Instant startedAt, long secondsLeft, List<ItemResponse> items) {}

    public record SummaryResponse(UUID id, AssessmentType type, String topicName, AssessmentStatus status, int minutes,
            Instant startedAt, int solved, int questions) {}

    public record GroupScore(String name, int solved, int questions) {}

    public record DifficultyScore(Difficulty difficulty, int solved, int questions) {}

    public record ResultResponse(int solved, int answered, int questions, int elapsedSeconds, List<GroupScore> byTopic,
            List<DifficultyScore> byDifficulty) {}

    private final AssessmentService tests;
    private final CatalogService catalog;
    private final Clock clock;

    public AssessmentController(AssessmentService tests, CatalogService catalog, Clock clock) {
        this.tests = tests;
        this.catalog = catalog;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    AssessmentResponse start(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody StartRequest body) {
        return respond(tests.start(me.getId(), body.requestId(), body.topicId(), body.minutes(), body.taskId()));
    }

    @GetMapping
    List<SummaryResponse> recent(@AuthenticationPrincipal AccountPrincipal me) {
        Map<String, String> names = catalog.topicNames();
        return tests.recent(me.getId()).stream().map(test -> new SummaryResponse(test.getId(), test.getType(),
                topicName(test, names), test.getStatus(), test.getMinutes(), test.getStartedAt(),
                solved(test.getItems()), test.getItems().size())).toList();
    }

    @GetMapping("/{id}")
    AssessmentResponse read(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return respond(tests.find(me.getId(), id));
    }

    @PutMapping("/{id}/answers/{position}")
    AssessmentResponse answer(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
            @PathVariable int position, @Valid @RequestBody AnswerRequest body) {
        return respond(tests.answer(me.getId(), id, position, body.solved(), body.elapsedSeconds(),
                body.confidence()));
    }

    @PostMapping("/{id}/submit")
    AssessmentResponse submit(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return respond(tests.submit(me.getId(), id));
    }

    @GetMapping("/{id}/result")
    ResultResponse result(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        Assessment test = tests.find(me.getId(), id);
        if (test.isOpen()) {
            throw new ApiException(HttpStatus.CONFLICT, "TEST_OPEN", "Submit the test to see its result.");
        }
        Map<String, QuestionContent> questions = questions(test);
        Map<String, String> names = catalog.topicNames();
        Map<String, List<AssessmentItem>> byTopic = test.getItems().stream().collect(Collectors.groupingBy(
                item -> names.get(questions.get(item.getQuestionId()).topicIds().getFirst())));
        Map<Difficulty, List<AssessmentItem>> byDifficulty = test.getItems().stream()
                .collect(Collectors.groupingBy(item -> questions.get(item.getQuestionId()).difficulty()));
        return new ResultResponse(solved(test.getItems()),
                (int) test.getItems().stream().filter(item -> item.getSolved() != null).count(),
                test.getItems().size(),
                test.getItems().stream().map(AssessmentItem::getElapsedSeconds).filter(Objects::nonNull)
                        .mapToInt(Integer::intValue).sum(),
                byTopic.entrySet().stream().sorted(Map.Entry.comparingByKey())
                        .map(group -> new GroupScore(group.getKey(), solved(group.getValue()), group.getValue().size()))
                        .toList(),
                Arrays.stream(Difficulty.values()).filter(byDifficulty::containsKey)
                        .map(level -> new DifficultyScore(level, solved(byDifficulty.get(level)),
                                byDifficulty.get(level).size()))
                        .toList());
    }

    private AssessmentResponse respond(Assessment test) {
        Map<String, QuestionContent> questions = questions(test);
        long left = test.isOpen() ? Math.max(0, Duration.between(clock.instant(), test.getEndsAt()).toSeconds()) : 0;
        return new AssessmentResponse(test.getId(), test.getType(), topicName(test, catalog.topicNames()),
                test.getStatus(), test.getMinutes(), test.getStartedAt(), left, test.getItems().stream().map(item -> {
                    QuestionContent question = questions.get(item.getQuestionId());
                    return new ItemResponse(item.getPosition(), item.getQuestionId(), question.title(),
                            question.statement(), question.difficulty(), question.estimatedMinutes(), item.getSolved(),
                            item.getElapsedSeconds(), item.getConfidence());
                }).toList());
    }

    private Map<String, QuestionContent> questions(Assessment test) {
        return catalog.questionsById(test.getItems().stream().map(AssessmentItem::getQuestionId).toList()).stream()
                .collect(Collectors.toMap(Question::getId, Question::content));
    }

    private static String topicName(Assessment test, Map<String, String> names) {
        return test.getTopicId() == null ? null : names.get(test.getTopicId());
    }

    private static int solved(List<AssessmentItem> items) {
        return (int) items.stream().filter(item -> Boolean.TRUE.equals(item.getSolved())).count();
    }
}
