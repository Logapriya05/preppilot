package com.preppilot.candidate.domain;

public record PreferenceDetails(
        DifficultyPolicy difficultyPolicy,
        RevisionPolicy revisionPolicy,
        boolean includeAssessments,
        int dailyQuestionTarget,
        int maxHardPerDay) {

    /** Names the set of defaults and policy meanings that saved preferences were made under. */
    public static final String POLICY_VERSION = "preferences-v1";

    public static final PreferenceDetails DEFAULTS =
            new PreferenceDetails(DifficultyPolicy.BALANCED, RevisionPolicy.STANDARD, true, 3, 1);
}
