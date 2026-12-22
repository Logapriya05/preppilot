package com.preppilot.scheduler;

import com.preppilot.scheduler.model.Earlier;
import com.preppilot.scheduler.model.Level;
import com.preppilot.scheduler.model.Pace;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.RevisionDue;
import com.preppilot.scheduler.model.TopicInput;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds scheduler inputs for tests: a chain of topics a, b, c, d and e, each needing the one before. */
final class Plans {
    static final LocalDate MONDAY = LocalDate.parse("2026-06-01");

    LocalDate from = MONDAY;
    LocalDate to = MONDAY.plusDays(29);
    Map<DayOfWeek, Integer> week = new EnumMap<>(DayOfWeek.class);
    Map<LocalDate, Integer> exceptions = new HashMap<>();
    List<TopicInput> topics = new ArrayList<>();
    List<QuestionInput> questions = new ArrayList<>();
    Set<String> used = new HashSet<>();
    List<RevisionDue> due = new ArrayList<>();
    List<PinnedTask> pinned = new ArrayList<>();
    int maxQuestions = 3;
    int maxHard = 1;
    boolean assessments = true;
    Earlier earlier = Earlier.NOTHING;

    static Plans chain() {
        Plans plans = new Plans().hours(120, 120);
        String previous = null;
        for (String id : List.of("a", "b", "c", "d", "e")) {
            plans.topics.add(topic(id, previous == null ? Set.of() : Set.of(previous), 0.7));
            plans.questionsFor(id, 6);
            previous = id;
        }
        return plans;
    }

    static TopicInput topic(String id, Set<String> prerequisites, double weakness) {
        return new TopicInput(id, prerequisites, weakness, 0.5, 40, 2, 0, false);
    }

    Plans questionsFor(String topic, int count) {
        for (int i = 0; i < count; i++) {
            Level level = Level.values()[i % 3];
            questions.add(new QuestionInput(topic + i, List.of(topic), level, 20 + 10 * level.ordinal(), 10));
        }
        return this;
    }

    Plans hours(int weekday, int weekend) {
        for (DayOfWeek day : DayOfWeek.values()) {
            week.put(day, day.getValue() > 5 ? weekend : weekday);
        }
        return this;
    }

    Plans days(int count) {
        to = from.plusDays(count - 1L);
        return this;
    }

    PlanningInput input() {
        return new PlanningInput(from, to, week, exceptions, topics, questions, used, due, pinned, maxQuestions,
                maxHard, Pace.BALANCED, List.of(3, 10), assessments, earlier);
    }
}
