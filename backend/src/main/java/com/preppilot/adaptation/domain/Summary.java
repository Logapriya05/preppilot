package com.preppilot.adaptation.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * The facts behind an update, from which the client writes its sentences.
 *
 * @param missed open tasks from days that have passed
 * @param deadlineBefore null when the date has not changed
 * @param weekMinutesBefore null when the weekly hours have not changed
 * @param weakerTopics topics where results are clearly below what the plan assumed
 */
public record Summary(int kept, int moved, int added, int removed, int missed, LocalDate deadlineBefore,
        LocalDate deadline, Integer weekMinutesBefore, int weekMinutes, List<String> weakerTopics,
        List<String> strongerTopics) {}
