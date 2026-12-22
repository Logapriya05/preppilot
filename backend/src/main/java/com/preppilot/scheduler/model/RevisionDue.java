package com.preppilot.scheduler.model;

import java.time.LocalDate;

/** A revision that earlier work has already made due, on or before or after the plan starts. */
public record RevisionDue(String questionId, String topicId, LocalDate due, int minutes) {}
