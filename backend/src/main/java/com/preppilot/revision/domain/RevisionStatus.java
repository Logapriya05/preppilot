package com.preppilot.revision.domain;

public enum RevisionStatus {
    ACTIVE,
    DONE,
    /** Closed without a result, because a new attempt started the chain again. */
    REPLACED
}
