package com.preppilot.revision.domain;

import com.preppilot.candidate.domain.RevisionPolicy;

/** How many days to wait before each revision. The numbers are a starting point, not proven best values. */
public final class Spacing {
    public static final String VERSION = "revision-v1";
    public static final int LONGEST = 60;

    private Spacing() {}

    public static int first(RevisionPolicy policy, Practised practised) {
        int days = switch (policy) {
            case LIGHT -> 7;
            case STANDARD -> 3;
            case FREQUENT -> 2;
        };
        return switch (practised) {
            case ALONE -> days;
            case WITH_HELP -> Math.max(1, days / 2);
            case NOT_SOLVED -> 1;
        };
    }

    public static int next(int days, Recall recall) {
        double next = switch (recall) {
            case AGAIN -> 1;
            case HARD -> days * 0.6;
            case GOOD -> days * 2.5;
            case EASY -> days * 4;
        };
        return (int) Math.clamp(Math.round(next), 1, LONGEST);
    }
}
