package com.preppilot.adaptation.domain;

import com.preppilot.scheduler.model.TaskType;
import java.time.LocalDate;

/**
 * What an update does to one piece of open work. Learning a topic is one piece, even when it takes several days, and
 * its dates are the days it ends.
 *
 * @param from its old day, or null if it is new
 * @param to its new day, or null if it is removed
 */
public record Change(Kind kind, TaskType type, String topicId, String questionId, LocalDate from, LocalDate to,
        int minutes, Reason reason) {
    public enum Kind {
        KEPT,
        MOVED,
        ADDED,
        REMOVED
    }

    public enum Reason {
        /** It stays where it was. */
        UNCHANGED,
        /** Its old day has passed. */
        MISSED,
        /** Its date now follows how well the question was remembered. */
        RECALL,
        /** Recent results in the topic are below what the plan assumed. */
        NEEDS_WORK,
        /** Recent results in the topic are better than the plan assumed. */
        GOING_WELL,
        /** The candidate marked the topic as finished. */
        TOPIC_FINISHED,
        /** Other work took its place, or left space for it. */
        MADE_TO_FIT
    }
}
