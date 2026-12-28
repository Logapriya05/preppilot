package com.preppilot.scheduler;

import static com.preppilot.scheduler.Plans.MONDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.algorithm.ScheduleValidator;
import com.preppilot.scheduler.algorithm.Scheduler;
import com.preppilot.scheduler.algorithm.TopicGraph;
import com.preppilot.scheduler.model.Earlier;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.Finding;
import com.preppilot.scheduler.model.Finding.Code;
import com.preppilot.scheduler.model.Level;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.ReasonCode;
import com.preppilot.scheduler.model.RevisionDue;
import com.preppilot.scheduler.model.Schedule;
import com.preppilot.scheduler.model.TaskType;
import com.preppilot.scheduler.model.TopicInput;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SchedulerTest {
    private final Scheduler scheduler = new Scheduler(Policy.CURRENT);

    @ParameterizedTest
    @ValueSource(ints = {6, 30, 50})
    void plansOfEveryLengthKeepTheHardConstraints(int days) {
        PlanningInput input = Plans.chain().days(days).hours(180, 300).input();
        Schedule schedule = scheduler.plan(input);
        assertThat(schedule.feasibility()).isNotEqualTo(Feasibility.INFEASIBLE);
        assertThat(schedule.tasks()).isNotEmpty();
        assertThat(ScheduleValidator.check(input, schedule.tasks())).isEmpty();
        assertThat(schedule.tasks()).allSatisfy(
                task -> assertThat(task.score().values()).allMatch(part -> part >= 0 && part <= 1));
    }

    @Test
    void enoughTimeIsFeasibleAndCoversEverythingAtAnEvenPace() {
        Schedule schedule = scheduler.plan(Plans.chain().days(50).input());
        assertThat(schedule.feasibility()).isEqualTo(Feasibility.FEASIBLE);
        assertThat(schedule.findings()).isEmpty();
        assertThat(practice(schedule)).hasSize(30);
        LocalDate lastNew = practice(schedule).getLast().date();
        assertThat(lastNew).isAfter(MONDAY.plusDays(30));
        assertThat(schedule.tasks()).anyMatch(task -> task.type() == TaskType.ASSESSMENT);
        assertThat(schedule.tasks()).anyMatch(task -> task.type() == TaskType.REVISION);
    }

    @Test
    void repairEvensOutTheDaysAndExplainsItself() {
        PlanningInput input = Plans.chain().days(50).input();
        Schedule before = new Scheduler(Policy.V1).plan(input);
        Schedule after = scheduler.plan(input);
        List<PlannedTask> moved = after.tasks().stream()
                .filter(task -> task.reasons().contains(ReasonCode.EVENS_OUT_DAYS)).toList();
        assertThat(moved).isNotEmpty().allMatch(task -> task.type() == TaskType.REVISION);
        assertThat(unevenness(after)).isLessThan(unevenness(before));
        assertThat(after.tasks()).hasSameSizeAs(before.tasks());
        assertThat(ScheduleValidator.check(input, after.tasks())).isEmpty();
    }

    @Test
    void timeForRevisionAndTestsIsEstimatedSeparately() {
        Schedule schedule = scheduler.plan(Plans.chain().days(50).input());
        assertThat(schedule.revisionMinutes()).isPositive();
        assertThat(schedule.testMinutes()).isEqualTo(3 * Policy.CURRENT.testMinutes());
        Plans without = Plans.chain().days(50);
        without.assessments = false;
        assertThat(scheduler.plan(without.input()).testMinutes()).isZero();
    }

    /** The sum of the squared minutes of each day, which is lowest when the same work is spread evenly. */
    private static long unevenness(Schedule schedule) {
        return schedule.tasks().stream()
                .collect(Collectors.groupingBy(PlannedTask::date, Collectors.summingLong(PlannedTask::minutes)))
                .values().stream().mapToLong(minutes -> minutes * minutes).sum();
    }

    @Test
    void sameInputInAnyOrderGivesTheSameSchedule() {
        Plans plans = Plans.chain();
        Schedule first = scheduler.plan(plans.input());
        Collections.shuffle(plans.topics, new Random(7));
        Collections.shuffle(plans.questions, new Random(7));
        assertThat(new Scheduler(Policy.CURRENT).plan(plans.input())).isEqualTo(first);
    }

    @Test
    void weekendHoursAndDaysOffAreRespected() {
        Plans plans = Plans.chain().hours(60, 0).days(45);
        plans.exceptions.put(MONDAY.plusDays(1), 0);
        plans.exceptions.put(MONDAY.plusDays(5), 90);
        Map<LocalDate, Integer> minutes = scheduler.plan(plans.input()).tasks().stream()
                .collect(Collectors.groupingBy(PlannedTask::date, Collectors.summingInt(PlannedTask::minutes)));
        assertThat(minutes).doesNotContainKey(MONDAY.plusDays(1)).containsKey(MONDAY.plusDays(5));
        minutes.forEach((date, total) -> {
            if (!date.equals(MONDAY.plusDays(5))) {
                assertThat(date.getDayOfWeek()).isLessThan(DayOfWeek.SATURDAY);
                assertThat(total).isLessThanOrEqualTo(60);
            }
        });
    }

    @Test
    void tightTimeKeepsRequiredWorkAndSaysWhatWasLeftOut() {
        Schedule schedule = scheduler.plan(Plans.chain().days(6).hours(120, 120).input());
        assertThat(schedule.feasibility()).isEqualTo(Feasibility.FEASIBLE_WITH_TRADEOFFS);
        assertThat(codes(schedule)).contains(Code.OPTIONAL_QUESTIONS_LEFT_OUT);
        Map<String, Long> perTopic =
                practice(schedule).stream().collect(Collectors.groupingBy(PlannedTask::topicId, Collectors.counting()));
        assertThat(perTopic).hasSize(5).allSatisfy((topic, count) -> assertThat(count).isGreaterThanOrEqualTo(2));
    }

    @Test
    void tooLittleTimeIsInfeasibleWithTheDeficitAndNoTasks() {
        Schedule schedule = scheduler.plan(Plans.chain().days(3).hours(60, 60).input());
        assertThat(schedule.feasibility()).isEqualTo(Feasibility.INFEASIBLE);
        assertThat(schedule.tasks()).isEmpty();
        assertThat(schedule.requiredMinutes()).isEqualTo(5 * (40 + 20 + 20));
        assertThat(schedule.findings()).anySatisfy(finding -> {
            assertThat(finding.code()).isEqualTo(Code.REQUIRED_WORK_DOES_NOT_FIT);
            assertThat(finding.amount()).isBetween(220L, 400L);
        });
    }

    @Test
    void noTimeAndDaysTooShortForAnyQuestionAreExplained() {
        assertThat(codes(scheduler.plan(Plans.chain().hours(0, 0).input()))).containsExactly(Code.NO_TIME);
        Schedule shortDays = scheduler.plan(Plans.chain().hours(15, 15).input());
        assertThat(shortDays.feasibility()).isEqualTo(Feasibility.INFEASIBLE);
        assertThat(shortDays.findings()).contains(new Finding(Code.DAYS_TOO_SHORT, 20, null));
    }

    @Test
    void longLearningIsSplitAcrossShortDays() {
        List<PlannedTask> learning = scheduler.plan(Plans.chain().hours(30, 30).days(60).input()).tasks().stream()
                .filter(task -> task.type() == TaskType.LEARN && task.topicId().equals("a"))
                .toList();
        assertThat(learning).hasSizeGreaterThan(1).allSatisfy(task ->
                assertThat(task.minutes()).isGreaterThanOrEqualTo(Policy.CURRENT.minimumLearnMinutes()));
        assertThat(learning.stream().mapToInt(PlannedTask::minutes).sum()).isEqualTo(40);
    }

    @Test
    void endBeforeStartAndCyclesAreRejected() {
        Plans reversed = Plans.chain();
        reversed.to = reversed.from.minusDays(1);
        assertThatThrownBy(reversed::input).isInstanceOf(IllegalArgumentException.class);

        Plans cyclic = Plans.chain();
        cyclic.topics.set(0, Plans.topic("a", Set.of("e"), 0.7));
        assertThatThrownBy(() -> scheduler.plan(cyclic.input())).isInstanceOf(TopicGraph.CycleException.class);
    }

    @Test
    void weakTopicGoesBeforeAnEqualOneAndSaysWhy() {
        Plans plans = new Plans().hours(120, 120);
        plans.topics.add(Plans.topic("a", Set.of(), 0.3));
        plans.topics.add(Plans.topic("z", Set.of(), 1));
        plans.questionsFor("a", 3).questionsFor("z", 3);
        PlannedTask first = scheduler.plan(plans.input()).tasks().getFirst();
        assertThat(first.topicId()).isEqualTo("z");
        assertThat(first.reasons()).contains(ReasonCode.WEAK_TOPIC);
        assertThat(first.score()).containsEntry("weakness", 1.0);
    }

    @Test
    void weakPrerequisiteStillComesBeforeTheTopicThatNeedsIt() {
        Plans plans = Plans.chain();
        plans.topics.set(4, Plans.topic("e", Set.of("d"), 1));
        plans.topics.set(3, Plans.topic("d", Set.of("c"), 1));
        assertThat(practice(scheduler.plan(plans.input())).stream().map(PlannedTask::topicId).distinct())
                .containsExactly("a", "b", "c", "d", "e");
    }

    @Test
    void finishedTopicsAndUsedQuestionsAreNotPlannedAgain() {
        Plans plans = Plans.chain();
        plans.topics.set(0, new TopicInput("a", Set.of(), 0, 0.5, 40, 2, 6, true));
        plans.used.addAll(Set.of("b0", "b1"));
        assertThat(practice(scheduler.plan(plans.input())))
                .noneMatch(task -> task.topicId().equals("a"))
                .extracting(PlannedTask::questionId).doesNotContain("b0", "b1").contains("b2");
    }

    @Test
    void revisionsWaitForTheirDateAndOverdueOnesComeFirst() {
        Plans plans = Plans.chain();
        plans.used.addAll(Set.of("a0", "a1"));
        plans.due.add(new RevisionDue("a0", "a", MONDAY.minusDays(6), 10));
        plans.due.add(new RevisionDue("a1", "a", MONDAY.plusDays(9), 10));
        List<PlannedTask> tasks = scheduler.plan(plans.input()).tasks();
        assertThat(tasks.getFirst().questionId()).isEqualTo("a0");
        assertThat(tasks.getFirst().reasons()).containsExactly(ReasonCode.REVISION_OVERDUE);
        PlannedTask later = tasks.stream().filter(task -> "a1".equals(task.questionId())).findFirst().orElseThrow();
        assertThat(later.date()).isAfterOrEqualTo(MONDAY.plusDays(9));
    }

    @Test
    void dailyLimitsHoldEvenWithPlentyOfTime() {
        Plans plans = Plans.chain().hours(600, 600).days(20);
        plans.maxQuestions = 2;
        plans.maxHard = 0;
        Schedule schedule = scheduler.plan(plans.input());
        assertThat(practice(schedule).stream().collect(Collectors.groupingBy(PlannedTask::date)).values())
                .allSatisfy(day -> assertThat(day).hasSizeLessThanOrEqualTo(2));
        assertThat(schedule.findings()).contains(new Finding(Code.OPTIONAL_QUESTIONS_LEFT_OUT, 10, null));
    }

    @Test
    void pinnedTaskStaysOnItsDayAndItsGroundworkMovesEarlier() {
        Plans plans = Plans.chain();
        LocalDate date = MONDAY.plusDays(6);
        plans.pinned.add(new PinnedTask(date, TaskType.PRACTICE, "c", "c1", 30));
        PlanningInput input = plans.input();
        Schedule schedule = scheduler.plan(input);
        assertThat(schedule.tasks()).filteredOn(PlannedTask::pinned).singleElement().satisfies(task -> {
            assertThat(task.date()).isEqualTo(date);
            assertThat(task.questionId()).isEqualTo("c1");
        });
        assertThat(ScheduleValidator.check(input, schedule.tasks())).isEmpty();
    }

    @Test
    void impossiblePinsAreReportedAsConflicts() {
        assertThat(codes(planWithPin(MONDAY, "e", "e0", 20))).contains(Code.PINNED_BEFORE_PREREQUISITES);
        assertThat(codes(planWithPin(MONDAY, "a", "a0", 121))).containsExactly(Code.PINNED_OVER_CAPACITY);
        assertThat(codes(planWithPin(MONDAY.minusDays(1), "a", "a0", 20))).containsExactly(Code.PINNED_OUTSIDE_PLAN);
    }

    @Test
    void aPinForSomethingNoLongerOfferedIsAConflict() {
        Plans withoutTopic = Plans.chain();
        withoutTopic.pinned.add(new PinnedTask(MONDAY, TaskType.LEARN, "gone", null, 40));
        assertThat(codes(scheduler.plan(withoutTopic.input()))).containsExactly(Code.PINNED_NOT_AVAILABLE);
        assertThat(codes(planWithPin(MONDAY, "a", "archived", 20))).containsExactly(Code.PINNED_NOT_AVAILABLE);
    }

    @Test
    void aRevisionPinnedBeforeItsQuestionIsAConflict() {
        Plans plans = Plans.chain();
        plans.pinned.add(new PinnedTask(MONDAY, TaskType.REVISION, "e", "e0", 10));
        assertThat(codes(scheduler.plan(plans.input()))).contains(Code.PINNED_BEFORE_PREREQUISITES);
        plans.used.add("e0");
        assertThat(scheduler.plan(plans.input()).feasibility()).isNotEqualTo(Feasibility.INFEASIBLE);
    }

    @Test
    void workDoneTodayCountsTowardTodaysLimitOnly() {
        Plans plans = Plans.chain().hours(300, 300);
        plans.topics.replaceAll(topic -> new TopicInput(topic.id(), Set.of(), 0.7, 0.5, 0, 2, 0, false));
        plans.earlier = new Earlier(2, 1, MONDAY.plusDays(1));
        plans.used.addAll(List.of("a0", "a1", "a2", "b0", "b1"));
        Schedule schedule = scheduler.plan(plans.input());
        List<PlannedTask> today = practice(schedule).stream().filter(task -> task.date().equals(MONDAY)).toList();
        assertThat(today).hasSizeLessThanOrEqualTo(1).noneMatch(task -> task.questionId().endsWith("2"));
        assertThat(schedule.tasks()).filteredOn(task -> task.type() == TaskType.ASSESSMENT).first()
                .satisfies(task -> assertThat(task.date()).isEqualTo(MONDAY.plusDays(1)));
    }

    @Test
    void questionWithTwoTopicsWaitsForBoth() {
        Plans plans = Plans.chain();
        plans.questions.add(new QuestionInput("mixed", List.of("d", "b"), Level.EASY, 20, 10));
        // Needs a later topic, so it could never be done while a is being covered.
        plans.questions.add(new QuestionInput("backwards", List.of("a", "e"), Level.EASY, 20, 10));
        PlanningInput input = plans.days(50).input();
        Schedule schedule = scheduler.plan(input);
        assertThat(ScheduleValidator.check(input, schedule.tasks())).isEmpty();
        assertThat(practice(schedule)).extracting(PlannedTask::questionId).contains("mixed").doesNotContain("backwards");
    }

    /** Many random shapes, each checked by the independent validator. The seed is fixed, so failures repeat. */
    @Test
    void randomInputsNeverBreakAHardConstraint() {
        Random random = new Random(20261222);
        int planned = 0;
        for (int round = 0; round < 400; round++) {
            Plans plans = Plans.chain().days(1 + random.nextInt(60));
            for (DayOfWeek day : DayOfWeek.values()) {
                plans.week.put(day, random.nextInt(9) * 30);
            }
            for (int i = random.nextInt(8); i > 0; i--) {
                plans.exceptions.put(MONDAY.plusDays(random.nextInt(60)), random.nextInt(3) * 60);
            }
            plans.maxQuestions = 1 + random.nextInt(5);
            plans.maxHard = random.nextInt(plans.maxQuestions + 1);
            plans.assessments = random.nextBoolean();
            if (random.nextInt(3) == 0) {
                String topic = List.of("a", "b", "c").get(random.nextInt(3));
                plans.pinned.add(new PinnedTask(
                        MONDAY.plusDays(random.nextInt(20)), TaskType.PRACTICE, topic, topic + "0", 20));
            }
            // Every other round continues a plan that is already partly done.
            if (round % 2 == 0) {
                for (QuestionInput question : List.copyOf(plans.questions)) {
                    if (random.nextInt(4) == 0) {
                        plans.used.add(question.id());
                        plans.due.add(new RevisionDue(question.id(), question.mainTopic(),
                                MONDAY.plusDays(random.nextInt(20) - 5L), question.reviewMinutes()));
                    }
                }
                plans.earlier = new Earlier(random.nextInt(4), random.nextInt(2), MONDAY.plusDays(random.nextInt(14)));
                plans.pinned.removeIf(pin -> plans.used.contains(pin.questionId()));
            }
            PlanningInput input = plans.input();
            Schedule schedule = scheduler.plan(input);
            if (schedule.feasibility() != Feasibility.INFEASIBLE) {
                planned++;
                assertThat(ScheduleValidator.check(input, schedule.tasks())).as("round %d", round).isEmpty();
            } else {
                assertThat(schedule.findings()).as("round %d", round).isNotEmpty();
            }
        }
        assertThat(planned).isGreaterThan(150);
    }

    private Schedule planWithPin(LocalDate date, String topic, String question, int minutes) {
        Plans plans = Plans.chain();
        plans.pinned.add(new PinnedTask(date, TaskType.PRACTICE, topic, question, minutes));
        return scheduler.plan(plans.input());
    }

    private static List<PlannedTask> practice(Schedule schedule) {
        return schedule.tasks().stream().filter(task -> task.type() == TaskType.PRACTICE).toList();
    }

    private static List<Code> codes(Schedule schedule) {
        return schedule.findings().stream().map(Finding::code).toList();
    }
}
