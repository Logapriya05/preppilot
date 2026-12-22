package com.preppilot.planning.domain;

import com.preppilot.scheduler.model.PlanningInput;
import java.util.Map;

/**
 * What a version was built from. Later edits to the profile or the catalogue do not change it, and running the named
 * algorithm version on the input gives the same schedule again.
 *
 * @param formatVersion how to read this snapshot; null in the oldest ones
 * @param basis for each topic, where its weakness comes from; null in the oldest snapshots
 */
public record PlanSnapshot(String targetRole, String targetCompany, String language, String timezone,
        String preferencesVersion, Integer formatVersion, Map<String, Basis> basis, PlanningInput input) {
    /** Raise this when a field changes its meaning. Snapshots without a number come before the first one. */
    public static final int FORMAT = 2;
}
