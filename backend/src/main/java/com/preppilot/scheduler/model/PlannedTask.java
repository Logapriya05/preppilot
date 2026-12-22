package com.preppilot.scheduler.model;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** sequence orders tasks within a day. score holds the parts that decided the placement, each from 0 to 1. */
public record PlannedTask(
        LocalDate date,
        int sequence,
        TaskType type,
        String topicId,
        String questionId,
        int minutes,
        boolean pinned,
        List<ReasonCode> reasons,
        Map<String, Double> score) {}
