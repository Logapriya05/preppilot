package com.preppilot.adaptation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class ReplanIntegrationTest {
    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;
    @Autowired MeterRegistry meters;
    Cookie asha;
    String plan;

    @BeforeEach
    void startPlan() throws Exception {
        asha = api.newAccount();
        api.setUp(asha, 49, 180);
        plan = api.read(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false), "$.id");
    }

    @Test
    void missedWorkMovesForwardAndFinishedWorkStays() throws Exception {
        moveIntoThePast(4);
        List<Map<String, Object>> before = tasks("");
        String learned = (String) before.getFirst().get("id");
        api.send(PATCH, "/tasks/" + learned + "/status", asha, Map.of("status", "DONE")).andExpect(status().isOk());
        api.send(GET, "/plans/" + plan + "/replan/suggestion", asha, null)
                .andExpect(jsonPath("$.trigger").value("MISSED_TASKS"));

        String preview = preview(1);
        assertThat(JsonPath.<String>read(preview, "$.trigger")).isEqualTo("MISSED_TASKS");
        assertThat(JsonPath.<List<String>>read(preview, "$.changes[?(@.reason == 'MISSED')].to")).isNotEmpty()
                .allSatisfy(date -> assertThat(LocalDate.parse(date)).isAfterOrEqualTo(TODAY));
        // No question has a result yet, so no revision can follow one.
        assertThat(JsonPath.<List<Object>>read(preview, "$.changes[?(@.reason == 'RECALL')]")).isEmpty();
        // Nothing has changed yet.
        assertThat(api.<Integer>read(GET, "/plans/active", asha, null, "$.version.number")).isEqualTo(1);

        accept(JsonPath.read(preview, "$.id")).andExpect(status().isOk())
                .andExpect(jsonPath("$.version.number").value(2))
                .andExpect(jsonPath("$.version.trigger").value("MISSED_TASKS"));
        List<Map<String, Object>> after = tasks("");
        assertThat(after.getFirst()).containsEntry("status", "DONE")
                .containsEntry("date", before.getFirst().get("date"))
                .containsEntry("topicId", before.getFirst().get("topicId"));
        assertThat(after).filteredOn(task -> task.get("status").equals("PENDING"))
                .allSatisfy(task -> assertThat(LocalDate.parse((String) task.get("date"))).isAfterOrEqualTo(TODAY));
        // The old version is still there, as it was.
        assertThat(tasks("?version=1")).hasSameSizeAs(before);
        api.send(GET, "/plans/" + plan + "/versions", asha, null)
                .andExpect(jsonPath("$[*].status", contains("ACTIVE", "SUPERSEDED")));
        api.send(GET, "/plans/" + plan + "/changes", asha, null).andExpect(jsonPath("$.length()").value(1));
        api.send(GET, "/plans/" + plan + "/replan/suggestion", asha, null)
                .andExpect(jsonPath("$.trigger").value(nullValue()));
    }

    @Test
    void recordedSkippedAndPinnedWorkIsRespected() throws Exception {
        List<Map<String, Object>> practice = tasks("").stream()
                .filter(task -> task.get("type").equals("PRACTICE")).toList();
        String solved = (String) practice.get(0).get("questionId");
        String skipped = (String) practice.get(1).get("questionId");
        Map<String, Object> pinned = practice.get(10);
        attempt(solved, "INDEPENDENT");
        api.send(PATCH, "/tasks/" + practice.get(1).get("id") + "/status", asha, Map.of("status", "SKIPPED"));
        api.send(POST, "/tasks/" + pinned.get("id") + "/pin", asha, Map.of("pinned", true));

        accept(JsonPath.read(preview(1), "$.id")).andExpect(status().isOk());
        List<Map<String, Object>> after = tasks("");
        assertThat(after).filteredOn(task -> solved.equals(task.get("questionId")) && task.get("type").equals("PRACTICE"))
                .singleElement().satisfies(task -> assertThat(task).containsEntry("status", "DONE"));
        assertThat(after).filteredOn(task -> skipped.equals(task.get("questionId")))
                .singleElement().satisfies(task -> assertThat(task).containsEntry("status", "SKIPPED"));
        assertThat(after).filteredOn(task -> task.get("pinned").equals(true)).singleElement().satisfies(task ->
                assertThat(task).containsEntry("date", pinned.get("date"))
                        .containsEntry("questionId", pinned.get("questionId")));
        // The review follows the queue: three days after solving it alone.
        assertThat(after).filteredOn(task -> solved.equals(task.get("questionId")) && task.get("type").equals("REVISION"))
                .first().satisfies(task -> assertThat(LocalDate.parse((String) task.get("date")))
                        .isAfterOrEqualTo(TODAY.plusDays(3)));
    }

    @Test
    void failuresBringMorePracticeInThatTopic() throws Exception {
        for (String question : List.of("budget-pair", "anagram-shelves", "longest-ticket-run")) {
            attempt(question, "UNSOLVED");
        }
        String preview = preview(1);
        assertThat(JsonPath.<String>read(preview, "$.trigger")).isEqualTo("LOW_PERFORMANCE");
        assertThat(JsonPath.<List<String>>read(preview, "$.summary.weakerTopics")).contains("Hashing");
    }

    @Test
    void solvingAloneIsNoticedToo() throws Exception {
        for (String question : List.of("budget-pair", "anagram-shelves", "longest-ticket-run")) {
            attempt(question, "INDEPENDENT");
        }
        String preview = preview(1);
        assertThat(JsonPath.<String>read(preview, "$.trigger")).isEqualTo("HIGH_PERFORMANCE");
        assertThat(JsonPath.<List<String>>read(preview, "$.summary.strongerTopics")).containsExactly("Hashing");
    }

    @Test
    void fewerHoursAndACloserDateAreNamed() throws Exception {
        api.setUp(asha, 49, 120);
        String preview = preview(1);
        assertThat(JsonPath.<String>read(preview, "$.trigger")).isEqualTo("AVAILABILITY_CHANGED");
        assertThat(JsonPath.<Integer>read(preview, "$.summary.weekMinutesBefore")).isEqualTo(7 * 180);
        api.setUp(asha, 2, 30);
        String impossible = preview(1);
        assertThat(JsonPath.<String>read(impossible, "$.trigger")).isEqualTo("DEADLINE_CHANGED");
        assertThat(JsonPath.<String>read(impossible, "$.feasibility")).isEqualTo("INFEASIBLE");
        accept(JsonPath.read(impossible, "$.id")).andExpect(status().isUnprocessableContent());
        assertThat(api.<Integer>read(GET, "/plans/active", asha, null, "$.version.number")).isEqualTo(1);
    }

    @Test
    void theSameRequestGivesTheSameProposal() throws Exception {
        Map<String, Object> body = Map.of("requestId", UUID.randomUUID(), "version", 1);
        String path = "/plans/" + plan + "/replan/preview";
        String first = api.read(POST, path, asha, body, "$.id");
        assertThat(api.<String>read(POST, path, asha, body, "$.id")).isEqualTo(first);
        accept(first).andExpect(jsonPath("$.version.number").value(2));
        accept(first).andExpect(status().isOk()).andExpect(jsonPath("$.version.number").value(2));
    }

    @Test
    void stalePreviewsAreRefused() throws Exception {
        String first = JsonPath.read(preview(1), "$.id");
        String second = JsonPath.read(preview(1), "$.id");
        accept(first).andExpect(status().isOk());
        accept(second).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_CHANGED"));
        api.send(POST, "/plans/" + plan + "/replan/preview", asha,
                Map.of("requestId", UUID.randomUUID(), "version", 1)).andExpect(jsonPath("$.code").value("PLAN_CHANGED"));

        String third = JsonPath.read(preview(2), "$.id");
        attempt("budget-pair", "INDEPENDENT");
        accept(third).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PREVIEW_OUTDATED"));
    }

    @Test
    void aRejectedUpdateChangesNothingAndIsNotSuggestedAgain() throws Exception {
        moveIntoThePast(4);
        String proposal = JsonPath.read(preview(1), "$.id");
        api.send(POST, "/plans/" + plan + "/replan/reject", asha, Map.of("proposalId", proposal))
                .andExpect(status().isNoContent());
        api.send(GET, "/plans/" + plan + "/replan/suggestion", asha, null)
                .andExpect(jsonPath("$.trigger").value(nullValue()));
        accept(proposal).andExpect(jsonPath("$.code").value("PROPOSAL_CLOSED"));
        assertThat(api.<Integer>read(GET, "/plans/active", asha, null, "$.version.number")).isEqualTo(1);
    }

    @Test
    void acceptingTwoUpdatesAtOnceMakesOneVersion() throws Exception {
        String first = JsonPath.read(preview(1), "$.id");
        String second = JsonPath.read(preview(1), "$.id");
        assertThat(together(() -> accept(first), () -> accept(second))).containsExactlyInAnyOrder(200, 409);
        api.send(GET, "/plans/" + plan + "/versions", asha, null)
                .andExpect(jsonPath("$[*].number", contains(2, 1)));
    }

    @Test
    void aTaskFinishedDuringAnUpdateIsNeverLost() throws Exception {
        for (int version = 1; version <= 5; version++) {
            String proposal = JsonPath.read(preview(version), "$.id");
            String question = (String) tasks("").stream()
                    .filter(task -> task.get("type").equals("PRACTICE") && task.get("status").equals("PENDING"))
                    .findFirst().orElseThrow().get("questionId");
            Callable<ResultActions> solve = () -> attempt(question, "INDEPENDENT");
            List<Integer> codes = together(() -> accept(proposal), solve);
            assertThat(codes).contains(201);
            assertThat(tasks("")).filteredOn(task -> question.equals(task.get("questionId"))
                    && task.get("type").equals("PRACTICE")).singleElement()
                    .satisfies(task -> assertThat(task).containsEntry("status", "DONE"));
            if (codes.contains(409)) {
                accept(JsonPath.read(preview(version), "$.id")).andExpect(status().isOk());
            }
        }
    }

    @Test
    void anotherCandidateCannotSeeOrAcceptAnUpdate() throws Exception {
        String proposal = JsonPath.read(preview(1), "$.id");
        Cookie ravi = api.newAccount();
        api.send(POST, "/plans/" + plan + "/replan/preview", ravi, Map.of("requestId", UUID.randomUUID(), "version", 1))
                .andExpect(status().isNotFound());
        for (String action : List.of("accept", "reject")) {
            api.send(POST, "/plans/" + plan + "/replan/" + action, ravi, Map.of("proposalId", proposal))
                    .andExpect(status().isNotFound());
        }
        api.send(GET, "/plans/" + plan + "/changes", ravi, null).andExpect(status().isNotFound());
        api.send(GET, "/plans/" + plan + "/replan/suggestion", ravi, null).andExpect(status().isNotFound());
    }

    private List<Integer> together(Callable<ResultActions> one, Callable<ResultActions> two) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(one, two));
            return List.of(results.get(0).get().andReturn().getResponse().getStatus(),
                    results.get(1).get().andReturn().getResponse().getStatus());
        }
    }

    private String preview(int version) throws Exception {
        return api.send(POST, "/plans/" + plan + "/replan/preview", asha,
                        Map.of("requestId", UUID.randomUUID(), "version", version))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private ResultActions accept(String proposal) throws Exception {
        return api.send(POST, "/plans/" + plan + "/replan/accept", asha, Map.of("proposalId", proposal));
    }

    private ResultActions attempt(String question, String outcome) throws Exception {
        return api.send(POST, "/attempts", asha, Map.of("requestId", UUID.randomUUID(), "questionId", question,
                "outcome", outcome, "hintsUsed", 0)).andExpect(status().isCreated());
    }

    private List<Map<String, Object>> tasks(String query) throws Exception {
        return api.read(GET, "/plans/" + plan + "/tasks" + query, asha, null, "$");
    }

    /** Makes the plan look as if it had started some days ago. */
    private void moveIntoThePast(int days) {
        jdbc.update("""
                UPDATE scheduled_tasks SET date = date - ? WHERE plan_version_id IN
                    (SELECT id FROM plan_versions WHERE plan_id = ?::uuid)""", days, plan);
        jdbc.update("UPDATE plan_versions SET starts_on = starts_on - ? WHERE plan_id = ?::uuid", days, plan);
    }

    @Test
    void moreHoursAndALaterDateAreUsed() throws Exception {
        api.setUp(asha, 49, 240);
        String preview = preview(1);
        assertThat(JsonPath.<String>read(preview, "$.trigger")).isEqualTo("AVAILABILITY_CHANGED");
        assertThat(JsonPath.<Integer>read(preview, "$.summary.weekMinutes")).isEqualTo(7 * 240);
        accept(JsonPath.read(preview, "$.id")).andExpect(status().isOk());

        api.setUp(asha, 70, 240);
        String later = preview(2);
        assertThat(JsonPath.<String>read(later, "$.trigger")).isEqualTo("DEADLINE_CHANGED");
        assertThat(JsonPath.<String>read(later, "$.summary.deadline")).isEqualTo(TODAY.plusDays(70).toString());
        accept(JsonPath.read(later, "$.id")).andExpect(status().isOk())
                .andExpect(jsonPath("$.version.endsOn").value(TODAY.plusDays(70).toString()));
    }

    @Test
    void aPinThatNoLongerFitsIsReportedAndNotDropped() throws Exception {
        Map<String, Object> pinned = tasks("").stream().filter(task -> task.get("type").equals("PRACTICE"))
                .skip(20).findFirst().orElseThrow();
        api.send(POST, "/tasks/" + pinned.get("id") + "/pin", asha, Map.of("pinned", true));
        api.send(POST, "/me/availability/exceptions", asha,
                Map.of("date", pinned.get("date"), "availableMinutes", 0)).andExpect(status().isCreated());
        String preview = preview(1);
        assertThat(JsonPath.<String>read(preview, "$.feasibility")).isEqualTo("INFEASIBLE");
        assertThat(JsonPath.<List<String>>read(preview, "$.findings[?(@.code == 'PINNED_OVER_CAPACITY')].subject"))
                .containsExactly((String) pinned.get("date"));
        assertThat(tasks("")).filteredOn(task -> task.get("pinned").equals(true)).hasSize(1);
    }

    @Test
    void aPinInATopicThatWasSwitchedOffIsExplained() throws Exception {
        Map<String, Object> pinned = tasks("").stream().filter(task -> task.get("type").equals("LEARN"))
                .skip(3).findFirst().orElseThrow();
        api.send(POST, "/tasks/" + pinned.get("id") + "/pin", asha, Map.of("pinned", true)).andExpect(status().isOk());
        jdbc.update("UPDATE topics SET active = false WHERE id = ?", pinned.get("topicId"));
        try {
            String preview = preview(1);
            assertThat(JsonPath.<String>read(preview, "$.feasibility")).isEqualTo("INFEASIBLE");
            assertThat(JsonPath.<List<String>>read(preview, "$.findings[*].code")).containsExactly("PINNED_NOT_AVAILABLE");
        } finally {
            jdbc.update("UPDATE topics SET active = true WHERE id = ?", pinned.get("topicId"));
        }
    }

    @Test
    void theSameRequestTwiceAtOnceGivesOneProposal() throws Exception {
        Map<String, Object> body = Map.of("requestId", UUID.randomUUID(), "version", 1);
        Callable<ResultActions> send = () -> api.send(POST, "/plans/" + plan + "/replan/preview", asha, body);
        assertThat(together(send, send)).containsExactly(200, 200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM rescheduling_events WHERE request_id = ?", Long.class,
                body.get("requestId"))).isEqualTo(1);
    }

    @Test
    void theTimeAnUpdateTakesIsMeasured() throws Exception {
        accept(JsonPath.read(preview(1), "$.id")).andExpect(status().isOk());
        for (String step : List.of("preview", "accept")) {
            assertThat(meters.get("preppilot.replan").tag("step", step).timer().count()).isPositive();
        }
        assertThat(meters.get("spring.data.repository.invocations").timers()).isNotEmpty();
    }
}
