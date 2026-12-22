package com.preppilot.candidate.api;

import com.preppilot.candidate.domain.AvailabilityException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AvailabilityResponse(Map<DayOfWeek, Integer> minutes, List<ExceptionResponse> exceptions) {
    public record ExceptionResponse(UUID id, LocalDate date, int availableMinutes, String reason) {
        static ExceptionResponse from(AvailabilityException exception) {
            return new ExceptionResponse(exception.getId(), exception.getDate(), exception.getAvailableMinutes(),
                    exception.getReason());
        }
    }
}
