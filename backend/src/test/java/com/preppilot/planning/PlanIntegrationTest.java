package com.preppilot.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import com.preppilot.planning.domain.PlanSnapshot;
import com.preppilot.scheduler.algorithm.Policy;
import com.preppilot.scheduler.algorithm.ScheduleValidator;
import com.preppilot.scheduler.algorithm.Scheduler;
import com.preppilot.scheduler.model.PlannedTask;
import com.preppilot.scheduler.model.Schedule;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class PlanIntegrationTest {
    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    Cookie asha;

    @BeforeEach
    void signIn() throws Exception {
        asha = api.newAccount();
    }

    @Test
    void fiftyDaysAtFourHoursGivesACompleteReproduciblePlan() throws Exception {
        setUp(asha, 49, 240);
        String preview = body(POST, "/plans/feasibility", null);
        assertThat(JsonPath.<String>read(preview, "$.feasibility")).isEqualTo("FEASIBLE");
        assertThat(JsonPath.<Integer>read(preview, "$.availableMinutes")).isEqualTo(50 * 240);
        // Other tests may add questions to the shared database.
        int questions = JsonPath.read(body(GET, "/questions", null), "$.totalItems");
        assertThat(JsonPath.<Integer>read(preview, "$.questions")).isEqualTo(questions);

        String planId = createPlan(asha);
        List<Map<String, Object>> tasks = JsonPath.read(body(GET, "/plans/" + planId + "/tasks", null), "$");
        assertThat(tasks.getFirst()).containsEntry("type", "LEARN").containsEntry("topicName", "Arrays and strings");
        assertThat(tasks).allSatisfy(task -> assertThat((List<?>) task.get("reasons")).isNotEmpty());

        PlanSnapshot snapshot = json.readValue(jdbc.queryForObject(
                "SELECT input_snapshot::text FROM plan_versions WHERE plan_id = ?::uuid", String.class, planId),
                PlanSnapshot.class);
        Schedule again = new Scheduler(Policy.V1).plan(snapshot.input());
        assertThat(ScheduleValidator.check(snapshot.input(), again.tasks())).isEmpty();
        assertThat(again.tasks()).extracting(PlannedTask::questionId)
                .containsExactlyElementsOf(tasks.stream().map(task -> (String) task.get("questionId")).toList());
    }

    @Test
    void laterProfileEditsDoNotChangeASavedPlan() throws Exception {
        setUp(asha, 49, 240);
        String planId = createPlan(asha);
        String before = body(GET, "/plans/" + planId + "/tasks", null);
        setUp(asha, 20, 60);
        assertThat(body(GET, "/plans/" + planId + "/tasks", null)).isEqualTo(before);
    }

    @Test
    void goalIsNeededAndImpossiblePlansAreNotCreated() throws Exception {
        api.send(POST, "/plans/feasibility", asha, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GOAL_NOT_SET"));
        setUp(asha, 5, 30);
        api.send(POST, "/plans/feasibility", asha, null).andExpect(jsonPath("$.feasibility").value("INFEASIBLE"));
        api.send(POST, "/plans", asha, options(true, false))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PLAN_INFEASIBLE"));
        api.send(GET, "/plans/active", asha, null).andExpect(status().isNotFound());
    }

    @Test
    void tradeoffsMustBeAcceptedFirst() throws Exception {
        setUp(asha, 29, 90);
        api.send(POST, "/plans", asha, options(false, false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRADEOFFS_NOT_ACCEPTED"));
        api.send(POST, "/plans", asha, options(true, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version.findings[0].code").value("OPTIONAL_QUESTIONS_LEFT_OUT"));
    }

    @Test
    void simultaneousCreationMakesOnePlan() throws Exception {
        setUp(asha, 49, 240);
        Callable<Integer> create =
                () -> api.send(POST, "/plans", asha, options(true, false)).andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(3)) {
            var results = pool.invokeAll(List.of(create, create, create));
            int created = 0;
            for (var result : results) {
                created += result.get() == 201 ? 1 : 0;
                assertThat(result.get()).isIn(201, 409);
            }
            assertThat(created).isEqualTo(1);
        }
    }

    @Test
    void replacingKeepsTheOldPlanReadable() throws Exception {
        setUp(asha, 49, 240);
        String first = createPlan(asha);
        api.send(POST, "/plans", asha, options(true, false)).andExpect(jsonPath("$.code").value("PLAN_EXISTS"));
        api.send(POST, "/plans", asha, options(true, true)).andExpect(status().isCreated());
        api.send(GET, "/plans/" + first + "/versions", asha, null).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void tasksCanBeFinishedSkippedAndPinned() throws Exception {
        setUp(asha, 49, 240);
        String task = firstTask(createPlan(asha));
        api.send(POST, "/tasks/" + task + "/pin", asha, Map.of("pinned", true))
                .andExpect(jsonPath("$.pinned").value(true));
        api.send(PATCH, "/tasks/" + task + "/status", asha, Map.of("status", "DONE"))
                .andExpect(jsonPath("$.status").value("DONE"));
        api.send(PATCH, "/tasks/" + task + "/status", asha, Map.of("status", "PENDING")).andExpect(status().isOk());
        api.send(PATCH, "/tasks/" + task + "/status", asha, Map.of("status", "SKIPPED")).andExpect(status().isOk());
        api.send(POST, "/tasks/" + task + "/pin", asha, Map.of("pinned", true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_NOT_PENDING"));
    }

    @Test
    void anotherCandidateCannotReachThePlanOrItsTasks() throws Exception {
        setUp(asha, 49, 240);
        String planId = createPlan(asha);
        String task = firstTask(planId);
        Cookie ravi = api.newAccount();
        api.send(GET, "/plans/active", ravi, null).andExpect(status().isNotFound());
        api.send(GET, "/plans/" + planId + "/tasks", ravi, null).andExpect(status().isNotFound());
        api.send(GET, "/plans/" + planId + "/versions", ravi, null).andExpect(status().isNotFound());
        api.send(PATCH, "/tasks/" + task + "/status", ravi, Map.of("status", "DONE")).andExpect(status().isNotFound());
        api.send(POST, "/tasks/" + task + "/pin", ravi, Map.of("pinned", true)).andExpect(status().isNotFound());
    }

    @Test
    void databaseAllowsOnlyOneActiveVersion() throws Exception {
        setUp(asha, 49, 240);
        String planId = createPlan(asha);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO plan_versions SELECT gen_random_uuid(), plan_id, 2, id, trigger, algorithm_version,
                    feasibility, status, starts_on, ends_on, input_snapshot, findings, available_minutes,
                    required_minutes, planned_minutes, created_by, created_at, lock_version
                FROM plan_versions WHERE plan_id = ?::uuid""", planId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void setUp(Cookie who, int daysAhead, int minutesADay) throws Exception {
        api.send(PUT, "/me/profile", who, Map.of("candidateType", "FRESHER", "experienceYears", 0, "targetRole",
                "SDE-1", "language", "Java", "selfRatedLevel", "BEGINNER", "interviewedBefore", false, "startDate",
                TODAY, "targetDate", TODAY.plusDays(daysAhead), "timezone", "UTC")).andExpect(status().isOk());
        api.send(PUT, "/me/availability", who, Map.of("minutes", Map.of("MONDAY", minutesADay, "TUESDAY", minutesADay,
                "WEDNESDAY", minutesADay, "THURSDAY", minutesADay, "FRIDAY", minutesADay, "SATURDAY", minutesADay,
                "SUNDAY", minutesADay))).andExpect(status().isOk());
    }

    private String createPlan(Cookie who) throws Exception {
        return JsonPath.read(api.send(POST, "/plans", who, options(true, false)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String firstTask(String planId) throws Exception {
        return JsonPath.read(body(GET, "/plans/" + planId + "/tasks", null), "$[0].id");
    }

    private String body(HttpMethod method, String path, Object content) throws Exception {
        return api.send(method, path, asha, content).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static Map<String, Boolean> options(boolean acceptTradeoffs, boolean replaceCurrent) {
        return Map.of("acceptTradeoffs", acceptTradeoffs, "replaceCurrent", replaceCurrent);
    }
}
