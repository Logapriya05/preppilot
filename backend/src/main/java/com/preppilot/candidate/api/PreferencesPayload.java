package com.preppilot.candidate.api;

import com.preppilot.candidate.domain.DifficultyPolicy;
import com.preppilot.candidate.domain.PreferenceDetails;
import com.preppilot.candidate.domain.RevisionPolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PreferencesPayload(
        @NotNull(message = "Choose how fast difficulty should rise.") DifficultyPolicy difficultyPolicy,
        @NotNull(message = "Choose how often to revise.") RevisionPolicy revisionPolicy,
        @NotNull(message = "Say whether to include tests.") Boolean includeAssessments,
        @NotNull(message = "Enter a daily number of questions.")
        @Min(value = 1, message = "Enter at least 1.") @Max(value = 20, message = "Enter 20 or less.")
        Integer dailyQuestionTarget,
        @NotNull(message = "Enter a daily limit for hard questions.")
        @Min(value = 0, message = "Enter 0 or more.") @Max(value = 20, message = "Enter 20 or less.")
        Integer maxHardPerDay,
        @Min(value = 0, message = "Enter 0 or more.") @Max(value = 20, message = "Enter 20 or less.")
        Integer breakMinutesPerHour) {

    PreferenceDetails toDetails() {
        return new PreferenceDetails(
                difficultyPolicy, revisionPolicy, includeAssessments, dailyQuestionTarget, maxHardPerDay,
                breakMinutesPerHour == null ? 0 : breakMinutesPerHour);
    }

    static PreferencesPayload from(PreferenceDetails details) {
        return new PreferencesPayload(details.difficultyPolicy(), details.revisionPolicy(),
                details.includeAssessments(), details.dailyQuestionTarget(), details.maxHardPerDay(),
                details.breakMinutesPerHour());
    }
}
