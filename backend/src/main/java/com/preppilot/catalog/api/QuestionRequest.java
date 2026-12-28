package com.preppilot.catalog.api;

import com.preppilot.catalog.domain.Difficulty;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.QuestionContent;
import com.preppilot.catalog.domain.QuestionStatus;
import com.preppilot.catalog.domain.SourceType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.validator.constraints.URL;

/** Without a priority, a question is EXTRA, so an import never changes plans by accident. */
public record QuestionRequest(
        @NotBlank(message = "Enter a title.") @Size(max = 120, message = "Use at most 120 characters.") String title,
        @NotBlank(message = "Enter a statement.") @Size(max = 4000, message = "Use at most 4000 characters.")
        String statement,
        @NotNull(message = "Choose a difficulty.") Difficulty difficulty,
        @NotEmpty(message = "Choose at least one topic.") @Size(max = 5, message = "Choose at most five topics.")
        List<@NotBlank String> topicIds,
        @NotBlank(message = "Enter a pattern.") @Size(max = 80, message = "Use at most 80 characters.") String pattern,
        @NotNull(message = "List the hints.") @Size(max = 6, message = "Use at most six hints.")
        List<@NotBlank @Size(max = 500) String> hints,
        @NotNull(message = "Enter the solving time.") @Min(5) @Max(240) Integer estimatedMinutes,
        @NotNull(message = "Enter the review time.") @Min(1) @Max(120) Integer reviewMinutes,
        @NotNull(message = "Choose a source type.") SourceType sourceType,
        @Size(max = 500) @URL(protocol = "https", message = "Enter a full https address.") String sourceUrl,
        @NotBlank(message = "Say who made it.") @Size(max = 200) String attribution,
        @NotBlank(message = "Say what permission you have.") @Size(max = 200) String licence,
        @NotNull(message = "Enter when the source was checked.") @PastOrPresent(message = "Use a past date.")
        LocalDate verifiedOn,
        @Size(max = 1000, message = "Use at most 1000 characters.") String inputLimits,
        @Size(max = 500) @URL(protocol = "https", message = "Enter a full https address.") String editorialUrl,
        @Size(max = 80) String prerequisiteQuestionId,
        Priority priority,
        @NotNull(message = "Choose a status.") QuestionStatus status) {

    @AssertTrue(message = "An external question needs its source address.")
    boolean isSourceGiven() {
        return sourceType != SourceType.EXTERNAL || (sourceUrl != null && !sourceUrl.isBlank());
    }

    QuestionContent toContent() {
        return new QuestionContent(title, statement, difficulty, topicIds, pattern, hints, estimatedMinutes,
                reviewMinutes, sourceType, given(sourceUrl),
                attribution, licence, verifiedOn, given(inputLimits), given(editorialUrl), given(prerequisiteQuestionId),
                priority == null ? Priority.EXTRA : priority);
    }

    private static String given(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
