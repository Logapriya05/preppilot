package com.preppilot.candidate.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.util.Map;

/** Minutes for each weekday. All seven must be present, so a missing day is never mistaken for a day off. */
public record WeekPayload(
        @NotNull(message = "Set your hours for each day.") @Size(min = 7, max = 7, message = "Set all seven days.")
        Map<DayOfWeek,
                @NotNull(message = "Set your hours for each day.")
                @Min(value = 0, message = "Hours cannot be negative.")
                @Max(value = MAX_DAILY_MINUTES, message = "Use at most 12 hours a day.") Integer> minutes) {

    static final int MAX_DAILY_MINUTES = 720;
}
