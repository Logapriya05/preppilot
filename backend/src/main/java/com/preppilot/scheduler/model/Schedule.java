package com.preppilot.scheduler.model;

import java.util.List;

/**
 * The scheduler's answer. tasks is empty when the plan is infeasible.
 *
 * @param availableMinutes all the candidate's time in the range
 * @param requiredMinutes learning and the minimum practice for each topic
 * @param wantedMinutes required work plus every optional question, before revision and tests
 * @param revisionMinutes every revision that all those questions would bring
 * @param testMinutes regular tests
 */
public record Schedule(
        String algorithmVersion,
        Feasibility feasibility,
        List<PlannedTask> tasks,
        List<Finding> findings,
        long availableMinutes,
        long requiredMinutes,
        long wantedMinutes,
        long revisionMinutes,
        long testMinutes,
        long plannedMinutes) {}
