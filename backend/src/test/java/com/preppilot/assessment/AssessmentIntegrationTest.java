package com.preppilot.assessment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import com.preppilot.assessment.domain.TestSelection;
import com.preppilot.assessment.domain.TestSelection.Candidate;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Priority;
import jakarta.servlet.http.Cookie;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class AssessmentIntegrationTest {
    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;
    @Autowired CatalogService catalog;
    Cookie asha;

    @BeforeEach
    void signIn() throws Exception {
        asha = api.newAccount();
    }

    private ResultActions start(UUID requestId, String topicId, int minutes, UUID taskId) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("requestId", requestId, "minutes", minutes));
        body.put("topicId", topicId);
        body.put("taskId", taskId);
        return api.send(POST, "/assessments", asha, body);
    }

    private String started(String topicId, int minutes) throws Exception {
        start(UUID.randomUUID(), topicId, minutes, null).andExpect(status().isCreated());
        return api.read(GET, "/assessments", asha, null, "$[0].id");
    }

    private ResultActions answer(String test, int position, boolean solved) throws Exception {
        return api.send(PUT, "/assessments/" + test + "/answers/" + position, asha,
                Map.of("solved", solved, "elapsedSeconds", 600));
    }

    private void runOut(String test) {
        jdbc.update("update assessments set started_at = started_at - interval '3 hours', "
                + "ends_at = ends_at - interval '3 hours' where id = ?::uuid", test);
    }

    @Test
    void aSubmittedTestIsScoredCountsAsEvidenceAndIsFinal() throws Exception {
        String test = started("two-pointers", 90);
        int questions = api.read(GET, "/assessments/" + test, asha, null, "$.items.length()");
        assertThat(questions).isGreaterThan(1);
        api.send(GET, "/assessments/" + test + "/result", asha, null).andExpect(status().isConflict());
        answer(test, 1, false).andExpect(status().isOk());
        answer(test, 1, true).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].solved").value(true));
        api.send(GET, "/attempts", asha, null).andExpect(jsonPath("$.totalItems").value(0));

        api.send(POST, "/assessments/" + test + "/submit", asha, null).andExpect(jsonPath("$.status").value("SUBMITTED"));
        api.send(POST, "/assessments/" + test + "/submit", asha, null).andExpect(jsonPath("$.status").value("SUBMITTED"));
        answer(test, 1, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TEST_CLOSED"));
        api.send(GET, "/assessments/" + test + "/result", asha, null)
                .andExpect(jsonPath("$.solved").value(1)).andExpect(jsonPath("$.answered").value(1))
                .andExpect(jsonPath("$.questions").value(questions)).andExpect(jsonPath("$.elapsedSeconds").value(600))
                .andExpect(jsonPath("$.byTopic[0].solved").value(1));
        // Only the answered question counts, once.
        api.send(GET, "/attempts", asha, null).andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].inTest").value(true))
                .andExpect(jsonPath("$.items[0].outcome").value("INDEPENDENT"));
        api.send(GET, "/revision/due", asha, null).andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void aTestWhoseTimeIsUpClosesItselfAndKeepsItsAnswers() throws Exception {
        String test = started(null, 60);
        answer(test, 1, true).andExpect(status().isOk());
        runOut(test);
        // The late answer is dropped.
        answer(test, 2, true).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.items[1].solved").value(nullValue()));
        api.send(GET, "/assessments/" + test + "/result", asha, null).andExpect(jsonPath("$.answered").value(1));
        // A new one can start.
        start(UUID.randomUUID(), null, 60, null).andExpect(status().isCreated());
    }

    @Test
    void onlyOneTestIsOpenAndARepeatedStartGivesTheSameOne() throws Exception {
        UUID request = UUID.randomUUID();
        start(request, null, 60, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("DIAGNOSTIC"));
        start(request, null, 60, null).andExpect(status().isCreated());
        start(UUID.randomUUID(), null, 60, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEST_OPEN"));
        api.send(GET, "/assessments", asha, null).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void submittingTwiceAtOnceRecordsTheAnswersOnce() throws Exception {
        String test = started("two-pointers", 60);
        answer(test, 1, true);
        Callable<Integer> submit = () -> api.send(POST, "/assessments/" + test + "/submit", asha, null)
                .andReturn().getResponse().getStatus();
        try (var threads = Executors.newFixedThreadPool(4)) {
            for (var answer : threads.invokeAll(List.of(submit, submit, submit, submit))) {
                assertThat(answer.get()).isEqualTo(200);
            }
        }
        api.send(GET, "/attempts", asha, null).andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void belongsToOneCandidate() throws Exception {
        String test = started("two-pointers", 60);
        Cookie ravi = api.newAccount();
        api.send(GET, "/assessments/" + test, ravi, null).andExpect(status().isNotFound());
        api.send(POST, "/assessments/" + test + "/submit", ravi, null).andExpect(status().isNotFound());
        api.send(PUT, "/assessments/" + test + "/answers/1", ravi, Map.of("solved", true, "elapsedSeconds", 5))
                .andExpect(status().isNotFound());
        api.send(GET, "/assessments", ravi, null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void refusesUnknownTopicsBadLengthsAndForeignTasks() throws Exception {
        start(UUID.randomUUID(), "no-such", 60, null).andExpect(status().isNotFound());
        start(UUID.randomUUID(), null, 5, null).andExpect(status().isBadRequest());
        start(UUID.randomUUID(), null, 60, UUID.randomUUID()).andExpect(status().isNotFound());
    }

    @Test
    void finishesThePlannedTestItWasStartedFrom() throws Exception {
        api.setUp(asha, 50, 240);
        String plan = api.read(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false), "$.id");
        String tasks = "/plans/" + plan + "/tasks";
        List<String> planned = api.read(GET, tasks, asha, null, "$[?(@.type == 'ASSESSMENT')].id");
        List<String> practice = api.read(GET, tasks, asha, null, "$[?(@.type == 'PRACTICE')].id");
        start(UUID.randomUUID(), null, 45, UUID.fromString(practice.getFirst())).andExpect(status().isBadRequest());
        start(UUID.randomUUID(), null, 45, UUID.fromString(planned.getFirst())).andExpect(status().isCreated());
        String test = api.read(GET, "/assessments", asha, null, "$[0].id");
        api.send(POST, "/assessments/" + test + "/submit", asha, null).andExpect(status().isOk());
        List<String> states = api.read(GET, tasks, asha, null, "$[?(@.id == '" + planned.getFirst() + "')].status");
        assertThat(states).containsExactly("DONE");
    }

    @Test
    void aFirstPlanUsesTheResultsOfADiagnostic() throws Exception {
        api.setUp(asha, 50, 240);
        String test = started(null, 60);
        answer(test, 1, true);
        api.send(POST, "/assessments/" + test + "/submit", asha, null);
        String solved = api.read(GET, "/assessments/" + test, asha, null, "$.items[0].questionId");
        String plan = api.read(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false), "$.id");
        List<String> practice = api.read(GET, "/plans/" + plan + "/tasks", asha, null,
                "$[?(@.type == 'PRACTICE')].questionId");
        List<String> revision = api.read(GET, "/plans/" + plan + "/tasks", asha, null,
                "$[?(@.type == 'REVISION')].questionId");
        assertThat(practice).isNotEmpty().doesNotContain(solved);
        assertThat(revision).contains(solved);
    }

    @Test
    void evenAShortTestOfTheRealCatalogueAsksMoreThanOneQuestion() {
        List<Candidate> all = catalog.activeQuestions(Priority.MUST).stream().map(question -> new Candidate(question.getId(),
                question.content().topicIds().getFirst(), question.content().difficulty(),
                question.content().estimatedMinutes(), null)).toList();
        for (int minutes : List.of(45, 60, 90)) {
            Map<Integer, Integer> tests = new TreeMap<>();
            for (int i = 0; i < 300; i++) {
                tests.merge(TestSelection.pick(all, minutes, new UUID(0, i)).size(), 1, Integer::sum);
            }
            assertThat(tests).as("tests of %d minutes by number of questions", minutes).doesNotContainKeys(0, 1);
        }
    }

    @Test
    void howSureTheCandidateIsIsKeptWithTheResult() throws Exception {
        String test = api.read(POST, "/assessments", asha, Map.of("requestId", UUID.randomUUID(), "minutes", 45), "$.id");
        api.send(PUT, "/assessments/" + test + "/answers/1", asha,
                        Map.of("solved", true, "elapsedSeconds", 60, "confidence", 4))
                .andExpect(jsonPath("$.items[0].confidence").value(4));
        api.send(PUT, "/assessments/" + test + "/answers/1", asha,
                Map.of("solved", true, "elapsedSeconds", 60, "confidence", 6)).andExpect(status().isBadRequest());
        api.send(POST, "/assessments/" + test + "/submit", asha, null).andExpect(status().isOk());
        api.send(GET, "/attempts", asha, null).andExpect(jsonPath("$.items[0].confidence").value(4));
    }
}
