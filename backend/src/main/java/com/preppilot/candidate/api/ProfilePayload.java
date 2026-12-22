package com.preppilot.candidate.api;

import com.preppilot.candidate.domain.CandidateType;
import com.preppilot.candidate.domain.ProfileDetails;
import com.preppilot.candidate.domain.SelfRatedLevel;
import com.preppilot.shared.error.ApiException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;

/** Used for both reading and saving, because the client edits exactly what it reads. */
public record ProfilePayload(
        @NotNull(message = "Choose fresher or experienced.") CandidateType candidateType,
        @NotNull(message = "Enter your years of experience.")
        @Min(value = 0, message = "Enter 0 or more.") @Max(value = 50, message = "Enter 50 or less.")
        Integer experienceYears,
        @NotBlank(message = "Enter the role you want.") @Size(max = 60, message = "Use at most 60 characters.")
        @Pattern(regexp = PLAIN_TEXT, message = "Use letters, numbers and simple punctuation.")
        String targetRole,
        @Size(max = 80, message = "Use at most 80 characters.")
        @Pattern(regexp = "|" + PLAIN_TEXT, message = "Use letters, numbers and simple punctuation.")
        String targetCompany,
        @NotBlank(message = "Choose a language.") @Size(max = 30, message = "Use at most 30 characters.")
        @Pattern(regexp = PLAIN_TEXT, message = "Use letters, numbers and simple punctuation.")
        String language,
        @NotNull(message = "Choose your level.") SelfRatedLevel selfRatedLevel,
        @NotNull(message = "Say whether you have interviewed before.") Boolean interviewedBefore,
        @NotNull(message = "Choose a start date.") LocalDate startDate,
        @NotNull(message = "Choose your interview date.") LocalDate targetDate,
        @NotBlank(message = "Choose a time zone.") @Size(max = 60, message = "Choose a time zone from the list.")
        String timezone) {

    private static final String PLAIN_TEXT = "[\\p{L}\\p{M}\\p{N} .,+#&'’()/\\-]+";

    ProfileDetails toDetails() {
        return new ProfileDetails(candidateType, experienceYears, targetRole.strip(),
                targetCompany == null || targetCompany.isBlank() ? null : targetCompany.strip(), language.strip(),
                selfRatedLevel, interviewedBefore, startDate, targetDate, zone());
    }

    static ProfilePayload from(ProfileDetails details) {
        return new ProfilePayload(details.candidateType(), details.experienceYears(), details.targetRole(),
                details.targetCompany(), details.language(), details.selfRatedLevel(), details.interviewedBefore(),
                details.startDate(), details.targetDate(), details.timezone().getId());
    }

    private ZoneId zone() {
        // Region names only: a fixed offset such as +05:30 would be wrong after a clock change.
        if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_TIMEZONE", "Choose a time zone from the list.");
        }
        return ZoneId.of(timezone);
    }
}
