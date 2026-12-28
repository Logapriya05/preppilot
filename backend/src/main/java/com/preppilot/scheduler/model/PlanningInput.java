package com.preppilot.scheduler.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything the scheduler needs. The same input and policy always give the same schedule.
 *
 * @param usedQuestions questions done earlier, which may come back only as revision
 * @param revisionGaps days from solving a question to each of its revisions, in rising order
 * @param earlier what was already done today, or null for a new plan
 * @param maxQuestions the most new questions on one day; revisions do not count
 */
public record PlanningInput(
        LocalDate from,
        LocalDate to,
        Map<DayOfWeek, Integer> week,
        Map<LocalDate, Integer> exceptions,
        List<TopicInput> topics,
        List<QuestionInput> questions,
        Set<String> usedQuestions,
        List<RevisionDue> revisionsDue,
        List<PinnedTask> pinned,
        int maxQuestions,
        int maxHard,
        Pace pace,
        List<Integer> revisionGaps,
        boolean assessments,
        Earlier earlier) {
    public PlanningInput {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("The plan ends before it starts");
        }
        week = Map.copyOf(week);
        exceptions = Map.copyOf(exceptions);
        topics = List.copyOf(topics);
        questions = List.copyOf(questions);
        usedQuestions = Set.copyOf(usedQuestions);
        revisionsDue = List.copyOf(revisionsDue);
        pinned = List.copyOf(pinned);
        revisionGaps = List.copyOf(revisionGaps);
        earlier = earlier == null ? Earlier.NOTHING : earlier;
    }

    public PlanningInput withQuestions(List<QuestionInput> others) {
        return new PlanningInput(from, to, week, exceptions, topics, others, usedQuestions, revisionsDue, pinned,
                maxQuestions, maxHard, pace, revisionGaps, assessments, earlier);
    }

    /** The minutes available on a date, before any spare time is held back. */
    public int minutesOn(LocalDate date) {
        Integer exception = exceptions.get(date);
        return exception != null ? exception : week.getOrDefault(date.getDayOfWeek(), 0);
    }
}
