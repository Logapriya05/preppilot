package com.preppilot.ai.infrastructure;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Prices are US dollars per million tokens. */
@Validated
@ConfigurationProperties("preppilot.ai")
public record AiProperties(
        @NotNull @Pattern(regexp = "claude|chat-completions") String service,
        String key,
        @NotBlank String baseUrl,
        @NotBlank String model,
        @NotNull Duration timeout,
        @Min(1) int maxOutputTokens,
        @Min(1) int callsAtOnce,
        @NotNull @PositiveOrZero BigDecimal dailyBudgetUsd,
        @NotNull @PositiveOrZero BigDecimal inputPrice,
        @NotNull @PositiveOrZero BigDecimal outputPrice) {

    /** Dollars per million tokens is the same number as millionths of a dollar per token. */
    public long costMicros(int inputTokens, int outputTokens) {
        return inputPrice.multiply(BigDecimal.valueOf(inputTokens))
                .add(outputPrice.multiply(BigDecimal.valueOf(outputTokens))).longValue();
    }

    public long dailyBudgetMicros() {
        return dailyBudgetUsd.movePointRight(6).longValue();
    }

    /** Leaves the key out of logs. */
    @Override
    public String toString() {
        return "AiProperties[model=" + model + "]";
    }
}
