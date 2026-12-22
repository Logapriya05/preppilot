package com.preppilot.catalog.api;

import com.preppilot.catalog.application.CatalogAdminService.TopicDetails;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** Leaving out the prerequisites keeps them as they are. */
public record TopicRequest(
        String parentId,
        @NotBlank(message = "Enter a name.") @Size(max = 80, message = "Use at most 80 characters.") String name,
        @NotBlank(message = "Enter a description.") @Size(max = 500, message = "Use at most 500 characters.")
        String description,
        @NotNull(message = "Enter the learning time.") @Min(5) @Max(240) Integer learnMinutes,
        @NotNull(message = "Enter a position.") @Min(0) Integer position,
        @NotNull(message = "Say whether the topic is active.") Boolean active,
        Set<@NotNull String> prerequisites) {
    TopicDetails toDetails() {
        return new TopicDetails(parentId, name, description, learnMinutes, position, active, prerequisites);
    }
}
