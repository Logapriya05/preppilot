package com.preppilot.planning.application;

import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.model.Level;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.RevisionDue;
import com.preppilot.scheduler.model.TopicInput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chooses how many "should solve" questions a plan gets, so that they fill free time and never crowd out the "must
 * solve" ones. The scheduler then plans them like any other question.
 */
public final class SpareTime {
    /** Part of the time and of the daily question limit to fill. The rest absorbs what an estimate cannot see. */
    private static final double FILL = 0.65;

    /** Medium questions first, because interviews ask those most, then easy, then hard. */
    private static final Comparator<QuestionInput> ORDER = Comparator
            .comparingInt((QuestionInput question) -> List.of(Level.MEDIUM, Level.EASY, Level.HARD).indexOf(question.level()))
            .thenComparing(QuestionInput::id);

    private SpareTime() {}

    /** The questions of the input, those that a pinned task needs, and as many others as fit, topic by topic. */
    public static List<QuestionInput> fill(PlanningInput input, List<QuestionInput> should) {
        Set<String> openTopics = input.topics().stream()
                .filter(topic -> !topic.completed()).map(TopicInput::id).collect(Collectors.toSet());
        Set<String> pinned = input.pinned().stream()
                .map(PinnedTask::questionId).filter(id -> id != null).collect(Collectors.toSet());
        List<QuestionInput> chosen = new ArrayList<>(input.questions());
        should.stream().filter(question -> pinned.contains(question.id())).forEach(chosen::add);

        List<LocalDate> days = input.from().datesUntil(input.to().plusDays(1))
                .filter(day -> input.minutesOn(day) > 0).toList();
        double minutes = FILL * days.stream().mapToInt(input::minutesOn).sum()
                - input.topics().stream().filter(topic -> !topic.completed()).mapToInt(TopicInput::learnMinutes).sum()
                - input.revisionsDue().stream().mapToInt(RevisionDue::minutes).sum()
                - (input.assessments() ? days.size() / Policy.CURRENT.testEveryDays() * Policy.CURRENT.testMinutes() : 0);
        double places = FILL * days.size() * input.maxQuestions();
        for (QuestionInput question : chosen) {
            if (openTopics.contains(question.mainTopic()) && !input.usedQuestions().contains(question.id())) {
                minutes -= cost(question, input);
                places--;
            }
        }

        Set<String> taken = new HashSet<>(input.usedQuestions());
        chosen.forEach(question -> taken.add(question.id()));
        Map<String, List<QuestionInput>> byTopic = should.stream()
                .filter(question -> openTopics.contains(question.mainTopic()) && !taken.contains(question.id()))
                .sorted(ORDER).collect(Collectors.groupingBy(QuestionInput::mainTopic));
        int rounds = byTopic.values().stream().mapToInt(List::size).max().orElse(0);
        for (int round = 0; round < rounds; round++) {
            for (TopicInput topic : input.topics()) {
                List<QuestionInput> own = byTopic.getOrDefault(topic.id(), List.of());
                if (round < own.size()) {
                    minutes -= cost(own.get(round), input);
                    places--;
                    if (minutes < 0 || places < 0) {
                        return chosen;
                    }
                    chosen.add(own.get(round));
                }
            }
        }
        return chosen;
    }

    private static int cost(QuestionInput question, PlanningInput input) {
        return question.minutes() + question.reviewMinutes() * input.revisionGaps().size();
    }
}
