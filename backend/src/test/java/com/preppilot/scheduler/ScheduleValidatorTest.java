package com.preppilot.scheduler;

import static com.preppilot.scheduler.Plans.MONDAY;
import static org.assertj.core.api.Assertions.assertThat;

import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.algorithm.ScheduleValidator;
import com.preppilot.scheduler.algorithm.ScheduleValidator.Rule;
import com.preppilot.scheduler.algorithm.Scheduler;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.TaskType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** Damages a good schedule in one way at a time and expects the matching rule to notice. */
class ScheduleValidatorTest {
    private final Plans plans = Plans.chain();

    @Test
    void noticesEachKindOfDamage() {
        assertThat(rulesAfter(tasks -> tasks.add(practice(MONDAY.minusDays(1), 0, "a", "a5", 20))))
                .contains(Rule.OUTSIDE_PLAN);
        assertThat(rulesAfter(tasks -> tasks.add(task(MONDAY.plusDays(2), TaskType.ASSESSMENT, 500))))
                .containsExactly(Rule.OVER_CAPACITY);
        assertThat(rulesAfter(tasks -> tasks.add(task(MONDAY.plusDays(2), TaskType.ASSESSMENT, 0))))
                .containsExactly(Rule.BAD_DURATION);
        assertThat(rulesAfter(tasks -> tasks.addFirst(practice(MONDAY, -1, "e", "e0", 1))))
                .contains(Rule.PREREQUISITE_MISSING, Rule.PRACTICE_BEFORE_LEARNING, Rule.QUESTION_REPEATED);
        assertThat(rulesAfter(tasks -> tasks.add(new PlannedTask(
                MONDAY, -1, TaskType.REVISION, "e", "e0", 1, false, List.of(), Map.of()))))
                .containsExactly(Rule.REVISION_BEFORE_PRACTICE);
        assertThat(rulesAfter(tasks -> tasks.add(practice(MONDAY.plusDays(2), 99, "a", "ghost", 1))))
                .contains(Rule.UNKNOWN_REFERENCE);
    }

    @Test
    void noticesDaysOffLimitsAndLostPins() {
        List<PlannedTask> tasks = goodSchedule();
        plans.exceptions.put(tasks.getFirst().date(), 0);
        plans.maxQuestions = 0;
        plans.maxHard = 0;
        plans.pinned.add(new PinnedTask(MONDAY, TaskType.LEARN, "a", null, 5));
        assertThat(rules(plans.input(), tasks))
                .contains(Rule.UNAVAILABLE_DATE, Rule.TOO_MANY_QUESTIONS, Rule.TOO_MANY_HARD, Rule.PIN_MISSING);
    }

    private List<Rule> rulesAfter(Consumer<List<PlannedTask>> damage) {
        List<PlannedTask> tasks = goodSchedule();
        damage.accept(tasks);
        return rules(plans.input(), tasks);
    }

    private List<PlannedTask> goodSchedule() {
        PlanningInput input = plans.input();
        List<PlannedTask> tasks = new ArrayList<>(new Scheduler(Policy.CURRENT).plan(input).tasks());
        assertThat(ScheduleValidator.check(input, tasks)).isEmpty();
        return tasks;
    }

    private static List<Rule> rules(PlanningInput input, List<PlannedTask> tasks) {
        return ScheduleValidator.check(input, tasks).stream().map(ScheduleValidator.Violation::rule).distinct().toList();
    }

    private static PlannedTask practice(LocalDate date, int sequence, String topic, String question, int minutes) {
        return new PlannedTask(
                date, sequence, TaskType.PRACTICE, topic, question, minutes, false, List.of(), Map.of());
    }

    private static PlannedTask task(LocalDate date, TaskType type, int minutes) {
        return new PlannedTask(date, 99, type, null, null, minutes, false, List.of(), Map.of());
    }
}
