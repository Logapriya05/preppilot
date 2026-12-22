package com.preppilot.revision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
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

@IntegrationTest
class RevisionIntegrationTest {
    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;
    Cookie asha;

    @BeforeEach
    void signIn() throws Exception {
        asha = api.newAccount();
    }

    @Test
    void eachReviewPlansTheNextAndIsKept() throws Exception {
        attempt("budget-pair", "INDEPENDENT");
        String first = openItem();
        api.send(POST, "/revision/" + first + "/complete", asha, Map.of("recall", "GOOD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intervalDays").value(8))
                .andExpect(jsonPath("$.dueOn").value(TODAY.plusDays(8).toString()));
        api.send(POST, "/revision/" + openItem() + "/complete", asha, Map.of("recall", "AGAIN"))
                .andExpect(jsonPath("$.dueOn").value(TODAY.plusDays(1).toString()));
        api.send(GET, "/revision/history", asha, null).andExpect(jsonPath("$[*].result", contains("AGAIN", "GOOD")));
        api.send(POST, "/revision/" + first + "/complete", asha, Map.of("recall", "EASY"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVISION_CLOSED"));
    }

    @Test
    void aNewAttemptRestartsTheChainWithoutADuplicate() throws Exception {
        attempt("budget-pair", "INDEPENDENT");
        attempt("budget-pair", "UNSOLVED");
        api.send(GET, "/revision/due", asha, null)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].dueOn").value(TODAY.plusDays(1).toString()));
    }

    @Test
    void reviewsLowerOrRaiseTheMasteryEstimate() throws Exception {
        attempt("budget-pair", "INDEPENDENT");
        api.send(POST, "/revision/" + openItem() + "/complete", asha, Map.of("recall", "AGAIN"));
        List<Double> recall = api.read(GET, "/analytics/topics", asha, null,
                "$.topics[?(@.topicId == 'hashing')].mastery.recall");
        assertThat(recall).containsExactly(0.0);
        api.send(GET, "/analytics/trends?topic=hashing", asha, null).andExpect(jsonPath("$.mastery.length()").value(2));
    }

    @Test
    void aRevisionTaskNeedsPracticeFirstAndThenFinishes() throws Exception {
        api.setUp(asha, 49, 240);
        String plan = api.read(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false), "$.id");
        List<Map<String, Object>> tasks =
                api.read(GET, "/plans/" + plan + "/tasks", asha, null, "$[?(@.type == 'REVISION')]");
        String path = "/tasks/" + tasks.getFirst().get("id") + "/recall";
        api.send(POST, path, asha, Map.of("recall", "GOOD"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_PRACTISED"));
        attempt((String) tasks.getFirst().get("questionId"), "INDEPENDENT");
        api.send(POST, path, asha, Map.of("recall", "GOOD")).andExpect(status().isOk());
        api.send(GET, "/analytics/overview", asha, null).andExpect(jsonPath("$.tasks.done").value(2));
    }

    @Test
    void movingAReviewKeepsTheReason() throws Exception {
        attempt("budget-pair", "INDEPENDENT");
        String item = openItem();
        String path = "/revision/" + item + "/reschedule";
        api.send(POST, path, asha, Map.of("dueOn", TODAY.minusDays(1), "reason", "Too early"))
                .andExpect(status().isBadRequest());
        api.send(POST, path, asha, Map.of("dueOn", TODAY.plusDays(5), "reason", " ")).andExpect(status().isBadRequest());
        api.send(POST, path, asha, Map.of("dueOn", TODAY.plusDays(5), "reason", "Travelling"))
                .andExpect(jsonPath("$.dueOn").value(TODAY.plusDays(5).toString()));
        assertThat(jdbc.queryForObject("SELECT reason FROM revision_moves WHERE item_id = ?::uuid", String.class, item))
                .isEqualTo("Travelling");
    }

    @Test
    void recordingTwiceAtOnceCountsOnce() throws Exception {
        attempt("budget-pair", "INDEPENDENT");
        String path = "/revision/" + openItem() + "/complete";
        Callable<Integer> complete = () ->
                api.send(POST, path, asha, Map.of("recall", "GOOD")).andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(complete, complete));
            assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 409);
        }
        api.send(GET, "/revision/history", asha, null).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void anotherCandidateCannotReachAReview() throws Exception {
        attempt("budget-pair", "INDEPENDENT");
        String item = openItem();
        Cookie ravi = api.newAccount();
        api.send(POST, "/revision/" + item + "/complete", ravi, Map.of("recall", "GOOD")).andExpect(status().isNotFound());
        api.send(POST, "/revision/" + item + "/reschedule", ravi, Map.of("dueOn", TODAY, "reason", "x"))
                .andExpect(status().isNotFound());
        api.send(GET, "/revision/due", ravi, null).andExpect(jsonPath("$.items.length()").value(0));
    }

    private String openItem() throws Exception {
        return api.read(GET, "/revision/due", asha, null, "$.items[0].id");
    }

    private void attempt(String question, String outcome) throws Exception {
        api.send(POST, "/attempts", asha, Map.of("requestId", UUID.randomUUID(), "questionId", question, "outcome",
                outcome, "hintsUsed", 0)).andExpect(status().isCreated());
    }
}
