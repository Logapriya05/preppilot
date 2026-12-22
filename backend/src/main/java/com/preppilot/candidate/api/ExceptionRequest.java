package com.preppilot.candidate.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ExceptionRequest(
        @NotNull(message = "Choose a date.") LocalDate date,
        @NotNull(message = "Enter the hours for that date.")
        @Min(value = 0, message = "Hours cannot be negative.")
        @Max(value = WeekPayload.MAX_DAILY_MINUTES, message = "Use at most 12 hours a day.")
        Integer availableMinutes,
        @Size(max = 100, message = "Use at most 100 characters.") String reason) {}
