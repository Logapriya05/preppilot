package com.preppilot.ai.api;

import com.preppilot.ai.application.AiService;
import com.preppilot.ai.application.GoalReader;
import com.preppilot.ai.domain.AiFeature;
import com.preppilot.candidate.application.CandidateService;
import com.preppilot.candidate.domain.ProfileDetails;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.identity.application.AccountPrincipal;
import com.preppilot.performance.application.AnalyticsService;
import com.preppilot.performance.domain.Mistake;
import com.preppilot.planning.application.PlanService;
import com.preppilot.shared.error.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {
    private static final int LONGEST_CODE = 6000;

    public enum Level { NEW, SOME, STRONG }

    public record StatusResponse(boolean available) {}

    /** hintsSeen counts the question's own hints that are open. earlierHints are hints the AI gave before. */
    public record HintRequest(
            @NotBlank @Size(max = 80) String questionId,
            @Min(0) @Max(20) int hintsSeen,
            @Size(max = 10) List<@NotBlank @Size(max = 2000) String> earlierHints,
            @Size(max = LONGEST_CODE, message = "Keep the code under 6,000 characters.") String code,
            boolean fullSolution) {}

    public record HintResponse(String text) {}

    public record ExplainRequest(@NotBlank @Size(max = 80) String questionId, @NotNull Level level) {}

    public record ExplainResponse(String summary, String howItWorks, String example, String commonMistake) {}

    public record ComplexityRequest(
            @NotBlank @Size(max = 80) String questionId,
            @NotBlank(message = "Paste your solution first.")
            @Size(max = LONGEST_CODE, message = "Keep the code under 6,000 characters.") String code) {}

    public record ComplexityResponse(String time, String space, String reason, String improvement) {}

    public record MistakeRequest(
            @NotBlank(message = "Write a note first.")
            @Size(max = 1000, message = "Keep the note under 1,000 characters.") String note) {}

    /** A suggestion. Nothing is saved until the candidate saves their result. */
    public record MistakeResponse(Mistake mistake, String reason) {}

    public record TextResponse(String text) {}

    /** today is the date where the candidate is. */
    public record GoalRequest(
            @NotBlank(message = "Describe your goal first.")
            @Size(max = 500, message = "Keep it under 500 characters.") String text,
            @NotNull LocalDate today) {}

    private final AnalyticsService analytics;
    private final PlanService plans;
    private final AiService ai;
    private final CatalogService catalog;
    private final CandidateService candidates;
    private final GoalReader goals;

    public AiController(AiService ai, CatalogService catalog, CandidateService candidates,
            AnalyticsService analytics, PlanService plans, GoalReader goals) {
        this.analytics = analytics;
        this.plans = plans;
        this.ai = ai;
        this.catalog = catalog;
        this.candidates = candidates;
        this.goals = goals;
    }

    @GetMapping("/status")
    StatusResponse status() {
        return new StatusResponse(ai.isOn());
    }

    @PostMapping("/hint")
    HintResponse hint(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody HintRequest body) {
        QuestionContent question = question(body.questionId());
        Map<String, Object> data = new HashMap<>();
        data.put("question", describe(question));
        data.put("hintsSeen", question.hints().stream().limit(body.hintsSeen()).toList());
        data.put("earlierHints", body.earlierHints() == null ? List.of() : body.earlierHints());
        data.put("code", body.code());
        data.put("language", candidates.profile(me.getId()).map(ProfileDetails::language).orElse(null));
        var answer = ai.ask(me.getId(), body.fullSolution() ? AiFeature.SOLUTION : AiFeature.HINT, data);
        return new HintResponse(answer.get("text"));
    }

    @PostMapping("/explain")
    ExplainResponse explain(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody ExplainRequest body) {
        QuestionContent question = question(body.questionId());
        var answer = ai.ask(me.getId(), AiFeature.EXPLAIN,
                Map.of("concept", question.pattern(), "level", body.level(), "question", describe(question)));
        return new ExplainResponse(answer.get("summary"), answer.get("howItWorks"), answer.get("example"),
                answer.get("commonMistake"));
    }

    @PostMapping("/complexity-review")
    ComplexityResponse complexity(@AuthenticationPrincipal AccountPrincipal me,
            @Valid @RequestBody ComplexityRequest body) {
        var answer = ai.ask(me.getId(), AiFeature.COMPLEXITY,
                Map.of("question", describe(question(body.questionId())), "code", body.code()));
        return new ComplexityResponse(answer.get("time"), answer.get("space"), answer.get("reason"),
                answer.get("improvement"));
    }

    @PostMapping("/mistake")
    MistakeResponse mistake(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody MistakeRequest body) {
        var answer = ai.ask(me.getId(), AiFeature.MISTAKE, Map.of("note", body.note()));
        Mistake mistake = Arrays.stream(Mistake.values()).filter(known -> known.name().equals(answer.get("mistake")))
                .findFirst().orElseThrow(AiService::badAnswer);
        return new MistakeResponse(mistake, answer.get("reason"));
    }

    /** A draft of the setup form. Nothing is saved until the candidate confirms it. */
    @PostMapping("/goal")
    GoalReader.Draft goal(@AuthenticationPrincipal AccountPrincipal me, @Valid @RequestBody GoalRequest body) {
        return goals.read(me.getId(), body.text().strip(), body.today());
    }

    /** Words for the numbers that AnalyticsService worked out. */
    @PostMapping("/progress-summary")
    TextResponse progress(@AuthenticationPrincipal AccountPrincipal me) {
        var results = analytics.overview(me.getId());
        if (results.counts().attempts() == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "NO_RESULTS", "Record a result first.");
        }
        List<Map<String, Object>> topics = analytics.topics(me.getId()).stream()
                .filter(topic -> topic.mastery() != null)
                .map(topic -> Map.<String, Object>of("name", topic.name(), "score", topic.mastery().score(),
                        "confidence", topic.mastery().confidence(), "questions", topic.mastery().sampleSize()))
                .toList();
        return new TextResponse(ai.ask(me.getId(), AiFeature.PROGRESS,
                Map.of("results", results, "topics", topics)).get("text"));
    }

    /** Words for the reasons that the scheduler saved with a task. */
    @PostMapping("/tasks/{id}/reasons")
    TextResponse reasons(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        var found = plans.task(me.getId(), id);
        var task = found.task();
        Map<String, Object> about = new HashMap<>();
        about.put("type", task.getType());
        about.put("date", task.getDate());
        about.put("topic", task.getTopicId() == null ? null : catalog.topicNames().get(task.getTopicId()));
        return new TextResponse(ai.ask(me.getId(), AiFeature.REASONS,
                Map.of("task", about, "reasons", found.decision().getReasonCodes())).get("text"));
    }

    private QuestionContent question(String id) {
        return catalog.publishedQuestion(id).content();
    }

    private static Map<String, Object> describe(QuestionContent question) {
        return Map.of("title", question.title(), "statement", question.statement());
    }
}
