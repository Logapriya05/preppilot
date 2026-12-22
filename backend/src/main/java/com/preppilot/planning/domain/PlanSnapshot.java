package com.preppilot.planning.domain;

import com.preppilot.scheduler.model.PlanningInput;

/**
 * What a version was built from. Later edits to the profile or the catalogue do not change it, and running the named
 * algorithm version on the input gives the same schedule again.
 */
public record PlanSnapshot(String targetRole, String targetCompany, String language, String timezone,
        String preferencesVersion, PlanningInput input) {}
