package com.preppilot.performance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import jakarta.servlet.http.Cookie;
import java.util.HashMap;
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
class PerformanceIntegrationTest {
    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;
    Cookie asha;

    @BeforeEach
    void signIn() throws Exception {
        asha = api.newAccount();
    }

    @Test
    void anAttemptFinishesItsTaskAndCannotBeUndone() throws Exception {
        Map<String, Object> task = practiceTask(newPlan());
        String id = (String) task.get("id");
        api.send(PATCH, "/tasks/" + id + "/status", asha, Map.of("status", "DONE"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RESULT_NEEDED"));
        // The task is found from the question alone.
        attempt((String) task.get("questionId"), "INDEPENDENT", Map.of("elapsedSeconds", 900))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.taskId").value(id));
        api.send(PATCH, "/tasks/" + id + "/status", asha, Map.of("status", "PENDING"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("RESULT_RECORDED"));
        api.send(GET, "/analytics/overview", asha, null).andExpect(jsonPath("$.tasks.done").value(1));
    }

    @Test
    void anAbandonedAttemptIsKeptButChangesNothingElse() throws Exception {
        String question = (String) practiceTask(newPlan()).get("questionId");
        attempt(question, "ABANDONED", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(nullValue()));
        api.send(GET, "/questions/" + question + "/attempts", asha, null).andExpect(jsonPath("$.length()").value(1));
        api.send(GET, "/analytics/overview", asha, null)
                .andExpect(jsonPath("$.tasks.done").value(0))
                .andExpect(jsonPath("$.counts.attempts").value(0))
                .andExpect(jsonPath("$.independentRate").value(nullValue()));
        api.send(GET, "/revision/due", asha, null).andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void theSameRequestCountsOnce() throws Exception {
        Map<String, Object> body = body("budget-pair", "INDEPENDENT", Map.of());
        String first = api.read(POST, "/attempts", asha, body, "$.id");
        String second = api.read(POST, "/attempts", asha, body, "$.id");
        assertThat(second).isEqualTo(first);
        api.send(GET, "/attempts", asha, null).andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void theSameRequestTwiceAtOnceCountsOnce() throws Exception {
        String question = (String) practiceTask(newPlan()).get("questionId");
        Map<String, Object> body = body(question, "INDEPENDENT", Map.of());
        Callable<Integer> send = () -> api.send(POST, "/attempts", asha, body).andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (var result : pool.invokeAll(List.of(send, send))) {
                assertThat(result.get()).isEqualTo(201);
            }
        }
        api.send(GET, "/attempts", asha, null).andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void aPageNumberBeyondReasonIsRefused() throws Exception {
        for (String list : List.of("/attempts", "/questions")) {
            api.send(GET, list + "?page=2147483647&size=100", asha, null).andExpect(status().isBadRequest());
        }
    }

    @Test
    void impossibleReportsAreRejected() throws Exception {
        attempt("budget-pair", "INDEPENDENT", Map.of("hintsUsed", 1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("HINTS_WERE_USED"));
        attempt("budget-pair", "UNSOLVED", Map.of("elapsedSeconds", 0)).andExpect(status().isBadRequest());
        attempt("budget-pair", "UNSOLVED", Map.of("confidence", 6)).andExpect(status().isBadRequest());
        attempt("no-such-question", "UNSOLVED", Map.of()).andExpect(status().isNotFound());
    }

    @Test
    void theOverviewAddsUpAndUsesTheMiddleTime() throws Exception {
        attempt("budget-pair", "INDEPENDENT", Map.of("elapsedSeconds", 600));
        attempt("anagram-shelves", "HINT_ASSISTED", Map.of("hintsUsed", 1, "elapsedSeconds", 1200));
        attempt("longest-ticket-run", "UNSOLVED", Map.of("elapsedSeconds", 21600));
        attempt("budget-pair", "INDEPENDENT", Map.of());
        api.send(GET, "/analytics/overview", asha, null)
                .andExpect(jsonPath("$.questions").value(3))
                .andExpect(jsonPath("$.counts.attempts").value(4))
                .andExpect(jsonPath("$.independentRate").value(0.5))
                .andExpect(jsonPath("$.hintRate").value(0.25))
                .andExpect(jsonPath("$.medianMinutes").value(20.0))
                .andExpect(jsonPath("$.timedMinutes").value(390))
                .andExpect(jsonPath("$.estimatedMinutes").value(20 + 25 + 30))
                .andExpect(jsonPath("$.byDifficulty[*].counts.attempts", contains(2, 2, 0)));
        api.send(GET, "/analytics/trends", asha, null)
                .andExpect(jsonPath("$.weeks.length()").value(8))
                .andExpect(jsonPath("$.weeks[7].counts.attempts").value(4));
    }

    @Test
    void mistakesAreCountedMostFrequentFirst() throws Exception {
        attempt("budget-pair", "INDEPENDENT", Map.of());
        attempt("budget-pair", "UNSOLVED", Map.of("mistake", "WRONG_APPROACH"));
        attempt("anagram-shelves", "UNSOLVED", Map.of("mistake", "EDGE_CASE"));
        attempt("longest-ticket-run", "HINT_ASSISTED", Map.of("hintsUsed", 1, "mistake", "EDGE_CASE"));
        api.send(GET, "/analytics/overview", asha, null)
                .andExpect(jsonPath("$.mistakes[*].mistake", contains("EDGE_CASE", "WRONG_APPROACH")))
                .andExpect(jsonPath("$.mistakes[*].count", contains(2, 1)));
    }

    @Test
    void masteryIsProvisionalAtFirstAndKeepsItsHistory() throws Exception {
        attempt("budget-pair", "UNSOLVED", Map.of());
        attempt("budget-pair", "INDEPENDENT", Map.of());
        Map<String, Object> mastery = hashing();
        assertThat(mastery).containsEntry("score", 60).containsEntry("confidence", "PROVISIONAL")
                .containsEntry("sampleSize", 1);
        api.send(GET, "/analytics/trends?topic=hashing", asha, null)
                .andExpect(jsonPath("$.mastery[*].score", contains(0, 60)));
    }

    @Test
    void anotherCandidateSeesNothingAndCannotFinishTheTask() throws Exception {
        Map<String, Object> task = practiceTask(newPlan());
        String question = (String) task.get("questionId");
        attempt(question, "INDEPENDENT", Map.of());
        Cookie ravi = api.newAccount();
        api.send(GET, "/questions/" + question + "/attempts", ravi, null).andExpect(jsonPath("$.length()").value(0));
        api.send(GET, "/analytics/overview", ravi, null).andExpect(jsonPath("$.questions").value(0));
        api.send(POST, "/attempts", ravi, body(question, "INDEPENDENT", Map.of("taskId", task.get("id"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingTheAccountErasesAttempts() throws Exception {
        String attempt = api.read(POST, "/attempts", asha, body("budget-pair", "UNSOLVED", Map.of()), "$.id");
        api.send(POST, "/me/deletion", asha, Map.of("password", TestApi.PASSWORD))
                .andExpect(status().is2xxSuccessful());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM question_attempts WHERE id = ?::uuid", Integer.class,
                attempt)).isZero();
    }

    private String newPlan() throws Exception {
        api.setUp(asha, 49, 240);
        return api.read(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false), "$.id");
    }

    private Map<String, Object> practiceTask(String plan) throws Exception {
        List<Map<String, Object>> tasks =
                api.read(GET, "/plans/" + plan + "/tasks", asha, null, "$[?(@.type == 'PRACTICE')]");
        return tasks.getFirst();
    }

    private Map<String, Object> hashing() throws Exception {
        List<Map<String, Object>> found =
                api.read(GET, "/analytics/topics", asha, null, "$.topics[?(@.topicId == 'hashing')].mastery");
        return found.getFirst();
    }

    private ResultActions attempt(String question, String outcome, Map<String, Object> more) throws Exception {
        return api.send(POST, "/attempts", asha, body(question, outcome, more));
    }

    private static Map<String, Object> body(String question, String outcome, Map<String, Object> more) {
        Map<String, Object> body = new HashMap<>(more);
        body.put("requestId", UUID.randomUUID());
        body.put("questionId", question);
        body.put("outcome", outcome);
        body.putIfAbsent("hintsUsed", 0);
        return body;
    }

    @Test
    void theStartAndALookAtTheSolutionAreKept() throws Exception {
        Map<String, Object> attempt = new HashMap<>(Map.of("requestId", UUID.randomUUID(), "questionId", "budget-pair",
                "outcome", "INDEPENDENT", "hintsUsed", 0, "startedAt", "2026-01-02T03:04:05Z", "solutionSeen", true));
        api.send(POST, "/attempts", asha, attempt).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SOLUTION_WAS_SEEN"));
        attempt.put("outcome", "EDITORIAL_ASSISTED");
        api.send(POST, "/attempts", asha, attempt).andExpect(status().isCreated())
                .andExpect(jsonPath("$.startedAt").value("2026-01-02T03:04:05Z"))
                .andExpect(jsonPath("$.solutionSeen").value(true));
        // A device whose clock is ahead cannot start an attempt after its end.
        attempt.put("requestId", UUID.randomUUID());
        attempt.put("startedAt", "2999-01-01T00:00:00Z");
        api.send(POST, "/attempts", asha, attempt).andExpect(status().isCreated());
    }
}
