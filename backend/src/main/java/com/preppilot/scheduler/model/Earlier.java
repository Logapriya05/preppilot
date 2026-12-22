package com.preppilot.scheduler.model;

import java.time.LocalDate;

/**
 * What happened before the first day's remaining work, when a plan is updated partway.
 *
 * @param questionsToday new questions already done on the first day, which count toward its limit
 * @param nextTest when the next test is due, or null to start counting on the first day
 */
public record Earlier(int questionsToday, int hardToday, LocalDate nextTest) {
    public static final Earlier NOTHING = new Earlier(0, 0, null);
}
