package com.preppilot.scheduler.model;

/** Why a task is in the plan. */
public enum ReasonCode {
    WEAK_TOPIC,
    UNLOCKS_LATER_TOPICS,
    COVERS_TOPIC,
    EXTRA_PRACTICE,
    MATCHES_LEVEL,
    REVISION_DUE,
    REVISION_OVERDUE,
    /** The repair pass moved it by a day or two to a lighter day. */
    EVENS_OUT_DAYS,
    REGULAR_TEST,
    PINNED
}
