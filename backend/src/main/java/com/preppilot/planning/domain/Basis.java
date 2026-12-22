package com.preppilot.planning.domain;

/** What a plan's idea of the candidate's level in a topic rests on. */
public enum Basis {
    /** The general level from the goal page, because nothing is known about this topic. */
    LEVEL,
    /** The candidate's own rating of this topic. */
    OWN_RATING,
    /** One or two results, mixed with one of the above. */
    RATING_AND_RESULTS,
    /** Enough results to replace the candidate's own view. */
    RESULTS
}
