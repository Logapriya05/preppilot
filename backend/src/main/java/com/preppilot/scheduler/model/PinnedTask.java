package com.preppilot.scheduler.model;

import java.time.LocalDate;

/** A task the candidate fixed to a date. topicId is null for a test, questionId for learning and tests. */
public record PinnedTask(LocalDate date, TaskType type, String topicId, String questionId, int minutes) {}
