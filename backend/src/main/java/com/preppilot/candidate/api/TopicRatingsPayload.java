package com.preppilot.candidate.api;

import com.preppilot.candidate.domain.TopicRating;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record TopicRatingsPayload(
        @NotNull(message = "Send your topic ratings.") @Size(max = 200, message = "Too many topics.")
        Map<String, @NotNull(message = "Choose a rating.") TopicRating> ratings) {}
