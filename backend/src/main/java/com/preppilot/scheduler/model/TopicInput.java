package com.preppilot.scheduler.model;

import java.util.Set;

/**
 * A topic as the scheduler sees it.
 *
 * @param weakness 0 for strong to 1 for weak
 * @param relevance how much the target role needs it, 0 to 1
 * @param learnMinutes study time still needed before practice; 0 if the candidate knows the basics
 * @param required how many new questions must be planned before the topic counts as covered
 * @param practised questions already done in this topic, which sets the starting difficulty
 * @param completed the candidate has finished this topic, so nothing new is planned for it
 */
public record TopicInput(
        String id,
        Set<String> prerequisites,
        double weakness,
        double relevance,
        int learnMinutes,
        int required,
        int practised,
        boolean completed) {
    public TopicInput {
        if (weakness < 0 || weakness > 1 || relevance < 0 || relevance > 1) {
            throw new IllegalArgumentException("Scores must be between 0 and 1: " + id);
        }
        if (learnMinutes < 0 || required < 0 || practised < 0) {
            throw new IllegalArgumentException("Counts and minutes must not be negative: " + id);
        }
        prerequisites = Set.copyOf(prerequisites);
    }
}
