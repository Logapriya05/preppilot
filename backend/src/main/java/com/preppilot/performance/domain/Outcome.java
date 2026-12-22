package com.preppilot.performance.domain;

/** How a question went. */
public enum Outcome {
    INDEPENDENT,
    HINT_ASSISTED,
    EDITORIAL_ASSISTED,
    UNSOLVED,
    /** Stopped early. It is kept in the history but says nothing about skill. */
    ABANDONED;

    public boolean solved() {
        return this == INDEPENDENT || this == HINT_ASSISTED || this == EDITORIAL_ASSISTED;
    }
}
