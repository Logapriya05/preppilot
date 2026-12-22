package com.preppilot.shared.security;

import java.time.Duration;

/** How often one caller may use a sensitive endpoint. */
public enum Limit {
    LOGIN_BY_ACCOUNT(10, Duration.ofMinutes(15)),
    LOGIN_BY_ADDRESS(60, Duration.ofMinutes(15)),
    REGISTER_BY_ADDRESS(20, Duration.ofHours(1)),
    RESET_BY_EMAIL(5, Duration.ofHours(1)),
    RESET_BY_ADDRESS(20, Duration.ofHours(1)),
    DELETE_BY_ACCOUNT(10, Duration.ofMinutes(15)),
    PLANNING_BY_ACCOUNT(30, Duration.ofMinutes(10)),
    AI_BY_ACCOUNT(20, Duration.ofHours(1));

    final int attempts;
    final Duration window;

    Limit(int attempts, Duration window) {
        this.attempts = attempts;
        this.window = window;
    }
}
