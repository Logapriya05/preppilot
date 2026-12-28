package com.preppilot.planning;

import static org.assertj.core.api.Assertions.assertThat;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.planning.application.PlanningInputs;
import com.preppilot.planning.application.SpareTime;
import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.algorithm.Scheduler;
import com.preppilot.scheduler.model.Feasibility;
import com.preppilot.scheduler.model.Finding;
import com.preppilot.scheduler.model.PinnedTask;
import com.preppilot.scheduler.model.PlanningInput;
import com.preppilot.scheduler.model.QuestionInput;
import com.preppilot.scheduler.model.Schedule;
import com.preppilot.scheduler.model.TaskType;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Plans over the real question bank, with and without its "should solve" questions. */
@IntegrationTest
class SpareTimeIntegrationTest {
    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlanningInputs inputs;
    private final Scheduler scheduler = new Scheduler(Policy.CURRENT);
    private List<QuestionInput> should;

    @BeforeEach
    void load() {
        should = inputs.questions(Priority.SHOULD);
    }

    @Test
    void spareTimeIsUsedAndNothingElseSuffers() throws Exception {
        int most = 0;
        for (int days : List.of(7, 14, 30, 49, 90, 180)) {
            for (int minutes : List.of(30, 60, 120, 240)) {
                PlanningInput plain = input(days, minutes);
                PlanningInput filled = plain.withQuestions(SpareTime.fill(plain, should));
                Schedule before = scheduler.plan(plain);
                Schedule after = scheduler.plan(filled);
                String where = days + " days of " + minutes + " minutes, " + filled.questions().size() + " questions";
                assertThat(after.feasibility()).as(where).isEqualTo(before.feasibility());
                assertThat(codes(before)).as(where).containsAll(codes(after));
                assertThat(practised(after)).as(where).containsAll(practised(before));
                most = Math.max(most, filled.questions().size());
            }
        }
        assertThat(most).isGreaterThan(200);
    }

    @Test
    void shortPlansKeepOnlyTheMustSolveQuestions() throws Exception {
        PlanningInput tight = input(14, 60);
        assertThat(SpareTime.fill(tight, should)).isEqualTo(tight.questions());
    }

    @Test
    void aPinnedQuestionStaysAvailable() throws Exception {
        PlanningInput tight = input(14, 60);
        QuestionInput wanted = should.getFirst();
        PlanningInput pinned = new PlanningInput(tight.from(), tight.to(), tight.week(), tight.exceptions(),
                tight.topics(), tight.questions(), Set.of(), List.of(), List.of(new PinnedTask(LocalDate.now(),
                        TaskType.PRACTICE, wanted.mainTopic(), wanted.id(), wanted.minutes())),
                tight.maxQuestions(), tight.maxHard(), tight.pace(), tight.revisionGaps(), true, null);
        assertThat(SpareTime.fill(pinned, should)).contains(wanted).hasSize(tight.questions().size() + 1);
    }

    private PlanningInput input(int days, int minutes) throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        api.setUp(api.register(email, TestApi.PASSWORD).andReturn().getResponse().getCookie(TestApi.SESSION),
                days - 1, minutes);
        return inputs.forNewPlan(jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, email)).input();
    }

    private static Set<String> practised(Schedule schedule) {
        return schedule.feasibility() == Feasibility.INFEASIBLE ? Set.of() : schedule.tasks().stream()
                .filter(task -> task.type() == TaskType.PRACTICE).map(task -> task.questionId()).collect(Collectors.toSet());
    }

    private static Set<Finding.Code> codes(Schedule schedule) {
        return schedule.findings().stream().map(Finding::code).collect(Collectors.toSet());
    }
}
