package com.preppilot.scheduler.model;

/** Something the candidate should know about the schedule. amount and subject depend on the code. */
public record Finding(Code code, long amount, String subject) {
    public enum Code {
        /** amount: optional questions that did not fit. */
        OPTIONAL_QUESTIONS_LEFT_OUT,
        /** amount: revisions that did not fit. */
        REVISIONS_LEFT_OUT,
        /** amount: tests that did not fit. */
        TESTS_LEFT_OUT,
        /** The day's spare time was needed for required work. */
        NO_SPARE_TIME,
        /** amount: required minutes that did not fit. */
        REQUIRED_WORK_DOES_NOT_FIT,
        /** amount: the shortest remaining required question; no single day has room for it. */
        DAYS_TOO_SHORT,
        /** There is no available time in the range. */
        NO_TIME,
        /** subject: the date. The pinned tasks need more time than the day has. */
        PINNED_OVER_CAPACITY,
        /** subject: the date. */
        PINNED_OVER_QUESTION_LIMIT,
        /** subject: the date. */
        PINNED_OUTSIDE_PLAN,
        /** subject: the question. It is already done or pinned twice. */
        PINNED_REPEATED,
        /** subject: the topic. The topic or the question was taken out of the catalogue, or changed topic. */
        PINNED_NOT_AVAILABLE,
        /** subject: the topic. Its groundwork cannot be finished before the pinned date. */
        PINNED_BEFORE_PREREQUISITES
    }
}
