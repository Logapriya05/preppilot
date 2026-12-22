package com.preppilot.candidate.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

/** The time a candidate has between two dates, both included. Breaks and spare time are not taken out here. */
public record StudyTime(int studyDays, long totalMinutes, int shortestStudyDayMinutes) {

    public static StudyTime between(
            LocalDate from, LocalDate to, Map<DayOfWeek, Integer> week, Map<LocalDate, Integer> exceptions) {
        int days = 0;
        long total = 0;
        int shortest = 0;
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            Integer exception = exceptions.get(date);
            int minutes = exception != null ? exception : week.getOrDefault(date.getDayOfWeek(), 0);
            if (minutes > 0) {
                shortest = days == 0 ? minutes : Math.min(shortest, minutes);
                days++;
                total += minutes;
            }
        }
        return new StudyTime(days, total, shortest);
    }
}
