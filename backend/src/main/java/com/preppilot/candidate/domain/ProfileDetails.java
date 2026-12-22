package com.preppilot.candidate.domain;

import java.time.LocalDate;
import java.time.ZoneId;

/** Everything a candidate enters about their goal. */
public record ProfileDetails(
        CandidateType candidateType,
        int experienceYears,
        String targetRole,
        String targetCompany,
        String language,
        SelfRatedLevel selfRatedLevel,
        boolean interviewedBefore,
        LocalDate startDate,
        LocalDate targetDate,
        ZoneId timezone) {}
