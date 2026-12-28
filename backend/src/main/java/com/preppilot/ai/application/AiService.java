package com.preppilot.ai.application;

import com.preppilot.ai.domain.AiFeature;
import com.preppilot.ai.domain.AiPrompt;
import com.preppilot.ai.domain.AiProvider;
import com.preppilot.ai.domain.AiReply;
import com.preppilot.ai.domain.AiUnavailableException;
import com.preppilot.ai.domain.AiUsage;
import com.preppilot.ai.domain.AiUsage.Status;
import com.preppilot.ai.infrastructure.AiProperties;
import com.preppilot.ai.infrastructure.AiUsageRepository;
import com.preppilot.shared.error.ApiException;
import com.preppilot.shared.security.Limit;
import com.preppilot.shared.security.RateLimiter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Asks the AI and checks its answer. Nothing here can reach a plan, a task or a mastery estimate, and no
 * database transaction is open while the provider answers.
 */
@Service
public class AiService {
    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private static final int LONGEST_FIELD = 8_000;

    private final Optional<AiProvider> provider;
    private final AiProperties settings;
    private final AiUsageRepository usage;
    private final RateLimiter limits;
    private final JsonMapper json;
    private final MeterRegistry meters;
    private final Clock clock;
    private final Semaphore slots;

    public AiService(Optional<AiProvider> provider, AiProperties settings, AiUsageRepository usage, RateLimiter limits,
            JsonMapper json, MeterRegistry meters, Clock clock) {
        this.provider = provider;
        this.settings = settings;
        this.usage = usage;
        this.limits = limits;
        this.json = json;
        this.meters = meters;
        this.clock = clock;
        this.slots = new Semaphore(settings.callsAtOnce());
    }

    public boolean isOn() {
        return provider.isPresent();
    }

    /** Returns a value for every field of the feature. */
    public Map<String, String> ask(UUID userId, AiFeature feature, Map<String, ?> data) {
        return ask(userId, feature, data, schema(feature), text -> read(feature, text));
    }

    /** For an answer with more than text fields. The schema must describe the type. */
    public <T> T ask(UUID userId, AiFeature feature, Map<String, ?> data, String schema, Class<T> type) {
        return ask(userId, feature, data, schema, text -> read(type, text));
    }

    private <T> T ask(UUID userId, AiFeature feature, Map<String, ?> data, String schema,
            Function<String, Optional<T>> reader) {
        AiProvider ai = provider.orElseThrow(() -> unavailable("AI_OFF", "AI help is not switched on."));
        limits.check(Limit.AI_BY_ACCOUNT, userId.toString());
        if (usage.costMicrosSince(clock.instant().truncatedTo(ChronoUnit.DAYS)) >= settings.dailyBudgetMicros()) {
            throw unavailable("AI_BUDGET_SPENT", "AI help has reached its limit for today. Try again tomorrow.");
        }
        // A slow provider may hold only a few request threads, so the rest of the app keeps answering.
        if (!slots.tryAcquire()) {
            throw unavailable("AI_BUSY", "AI help is busy. Try again in a moment.");
        }
        try {
            return call(ai, userId, feature, new AiPrompt(feature.instructions(), json.writeValueAsString(data), schema), reader);
        } finally {
            slots.release();
        }
    }

    private <T> T call(AiProvider ai, UUID userId, AiFeature feature, AiPrompt prompt,
            Function<String, Optional<T>> reader) {
        long started = System.nanoTime();
        AiReply reply;
        try {
            reply = ai.ask(prompt);
        } catch (AiUnavailableException e) {
            log.warn("AI call for {} failed: {}", feature, e.getCause().toString());
            save(ai, userId, feature, Status.FAILED, 0, 0, started);
            throw unavailable("AI_UNAVAILABLE", "AI help is not available right now. Everything else still works.");
        }
        Optional<T> answer = reply.ending() == AiReply.Ending.COMPLETE ? reader.apply(reply.text()) : Optional.empty();
        Status status = answer.isPresent() ? Status.ANSWERED
                : reply.ending() == AiReply.Ending.REFUSED ? Status.REFUSED : Status.INVALID;
        save(ai, userId, feature, status, reply.inputTokens(), reply.outputTokens(), started);
        return answer.orElseThrow(() -> status == Status.REFUSED
                ? new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "AI_DECLINED", "The AI declined to answer this one.")
                : badAnswer());
    }

    /** Empty unless the text is an object with exactly the expected fields, each holding some text. */
    private Optional<Map<String, String>> read(AiFeature feature, String text) {
        JsonNode answer;
        try {
            answer = json.readTree(text);
        } catch (JacksonException | IllegalArgumentException e) {
            return Optional.empty();
        }
        boolean valid = answer.isObject() && answer.size() == feature.fields().size()
                && feature.fields().stream().allMatch(field -> answer.path(field).isString()
                        && !answer.path(field).stringValue().isBlank()
                        && answer.path(field).stringValue().length() <= LONGEST_FIELD);
        return valid ? Optional.of(feature.fields().stream()
                .collect(Collectors.toMap(field -> field, field -> answer.path(field).stringValue().strip())))
                : Optional.empty();
    }

    private <T> Optional<T> read(Class<T> type, String text) {
        try {
            return Optional.ofNullable(json.readValue(text, type));
        } catch (JacksonException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String schema(AiFeature feature) {
        return json.writeValueAsString(Map.of(
                "type", "object",
                "properties", feature.fields().stream()
                        .collect(Collectors.toMap(field -> field, field -> Map.of("type", "string"))),
                "required", feature.fields(),
                "additionalProperties", false));
    }

    private void save(AiProvider ai, UUID userId, AiFeature feature, Status status, int input, int output, long started) {
        Duration taken = Duration.ofNanos(System.nanoTime() - started);
        Timer.builder("preppilot.ai").description("Time for one AI answer, with its retry")
                .tags("feature", feature.name(), "status", status.name()).publishPercentiles(0.5, 0.95)
                .register(meters).record(taken);
        meters.counter("preppilot.ai.tokens", "kind", "input").increment(input);
        meters.counter("preppilot.ai.tokens", "kind", "output").increment(output);
        usage.save(new AiUsage(userId, feature, ai.name(), ai.model(), status, input, output,
                settings.costMicros(input, output), (int) taken.toMillis(), clock.instant()));
    }

    /** For an answer that has the right fields but makes no sense in one of them. */
    public static ApiException badAnswer() {
        return unavailable("AI_BAD_ANSWER", "The AI’s answer was not usable. Try again.");
    }

    private static ApiException unavailable(String code, String message) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
