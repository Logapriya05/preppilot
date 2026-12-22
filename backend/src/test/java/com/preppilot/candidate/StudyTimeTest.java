package com.preppilot.candidate;

import static org.assertj.core.api.Assertions.assertThat;

import com.preppilot.candidate.domain.StudyTime;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StudyTimeTest {
    private static final LocalDate MONDAY = LocalDate.parse("2026-06-01");
    private static final Map<DayOfWeek, Integer> WEEK = Map.of(DayOfWeek.MONDAY, 120, DayOfWeek.SATURDAY, 240);

    @Test
    void addsUpEachWeekdayIncludingBothEnds() {
        assertThat(StudyTime.between(MONDAY, MONDAY.plusDays(7), WEEK, Map.of()))
                .isEqualTo(new StudyTime(3, 480, 120));
    }

    @Test
    void exceptionReplacesTheRuleInBothDirections() {
        Map<LocalDate, Integer> exceptions = Map.of(MONDAY, 0, MONDAY.plusDays(1), 60);
        assertThat(StudyTime.between(MONDAY, MONDAY.plusDays(6), WEEK, exceptions))
                .isEqualTo(new StudyTime(2, 300, 60));
    }

    @Test
    void ignoresExceptionsOutsideTheRange() {
        assertThat(StudyTime.between(MONDAY, MONDAY, WEEK, Map.of(MONDAY.plusDays(1), 60)))
                .isEqualTo(new StudyTime(1, 120, 120));
    }

    @Test
    void noTimeAndPassedDatesGiveNothing() {
        assertThat(StudyTime.between(MONDAY, MONDAY.plusDays(30), Map.of(), Map.of()))
                .isEqualTo(new StudyTime(0, 0, 0));
        assertThat(StudyTime.between(MONDAY, MONDAY.minusDays(1), WEEK, Map.of()))
                .isEqualTo(new StudyTime(0, 0, 0));
    }
}
