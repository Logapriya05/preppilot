package com.preppilot.candidate.domain;

public record PreferenceDetails(
        DifficultyPolicy difficultyPolicy,
        RevisionPolicy revisionPolicy,
        boolean includeAssessments,
        int dailyQuestionTarget,
        int maxHardPerDay,
        int breakMinutesPerHour) {

    /** Names the set of defaults and policy meanings that saved preferences were made under. */
    public static final String POLICY_VERSION = "preferences-v1";

    public static final PreferenceDetails DEFAULTS =
            new PreferenceDetails(DifficultyPolicy.BALANCED, RevisionPolicy.STANDARD, true, 3, 1, 0);

    /** The minutes of a study day that are left for work. */
    public int withoutBreaks(int minutes) {
        return minutes * (60 - breakMinutesPerHour) / 60;
    }
}
