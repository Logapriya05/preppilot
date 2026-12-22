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
    REGULAR_TEST,
    PINNED
}
