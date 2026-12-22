package com.preppilot.candidate.api;

import java.time.LocalDate;

/**
 * What the home page needs to know about setup. crowdedDay is set when the daily question target does not fit the
 * candidate's shortest study day, at an assumed number of minutes per question.
 */
public record SetupResponse(
        boolean goalSet, LocalDate targetDate, int studyDays, long totalMinutes, CrowdedDay crowdedDay) {

    public record CrowdedDay(int availableMinutes, int questions, int assumedMinutesPerQuestion) {}
}
