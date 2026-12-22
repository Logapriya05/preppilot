package com.preppilot.performance.domain;

/** What the candidate reports. Everything but the outcome and the hint count may be null. */
public record AttemptDetails(Outcome outcome, Integer elapsedSeconds, int hintsUsed, Integer confidence,
        Mistake mistake, String note) {}
