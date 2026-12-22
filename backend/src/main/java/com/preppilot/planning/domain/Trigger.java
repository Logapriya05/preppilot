package com.preppilot.planning.domain;

/** What caused a plan version. */
public enum Trigger {
    INITIAL,
    DEADLINE_CHANGED,
    AVAILABILITY_CHANGED,
    MISSED_TASKS,
    LOW_PERFORMANCE,
    HIGH_PERFORMANCE,
    MANUAL_REPLAN
}
