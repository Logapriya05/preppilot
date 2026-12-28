package com.preppilot.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import com.preppilot.catalog.application.CatalogService;
import com.preppilot.catalog.domain.Priority;
import com.preppilot.catalog.domain.Question;
import com.preppilot.catalog.domain.Topic;
import com.preppilot.scheduler.algorithm.TopicGraph;
import jakarta.servlet.http.Cookie;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class CatalogIntegrationTest {
    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;
    @Autowired CatalogService catalog;

    /** Unique per test, so tests do not see each other's questions. */
    private final String id = "test-" + UUID.randomUUID();
    Cookie candidate;
    Cookie admin;

    @BeforeEach
    void signIn() throws Exception {
        candidate = api.newAccount();
        String email = UUID.randomUUID() + "@example.com";
        api.register(email, TestApi.PASSWORD);
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE email = ?", email);
        admin = api.login(email, TestApi.PASSWORD).andReturn().getResponse().getCookie(TestApi.SESSION);
    }

    @Test
    void starterCatalogueCoversEveryTopicAndHasNoCycle() {
        List<Topic> topics = catalog.activeTopics();
        List<Question> questions = catalog.activeQuestions(Priority.MUST);
        assertThat(topics).hasSizeGreaterThanOrEqualTo(13);
        assertThat(TopicGraph.order(topics.stream().collect(Collectors.toMap(Topic::getId, Topic::getPrerequisites))))
                .startsWith("arrays-strings");
        for (String topic : List.of("arrays-strings", "graphs", "dynamic-programming")) {
            assertThat(questions).filteredOn(q -> q.content().topicIds().getFirst().equals(topic)).hasSize(5);
        }
        assertThat(questions).filteredOn(q -> !q.getId().startsWith("test-")).hasSize(65).allSatisfy(q ->
                assertThat(jdbc.queryForObject("SELECT normalized_title FROM questions WHERE id = ?", String.class,
                        q.getId())).isEqualTo(Question.normalizeTitle(q.content().title())));
    }

    @Test
    void filtersSearchesAndPages() throws Exception {
        api.send(GET, "/questions?topic=graphs&difficulty=HARD", candidate, null)
                .andExpect(jsonPath("$.items[*].difficulty", everyItem(is("HARD"))))
                .andExpect(jsonPath("$.items[*].id", hasItem("cheapest-delivery")));
        api.send(GET, "/questions?search=Rain on", candidate, null)
                .andExpect(jsonPath("$.items[0].id").value("rain-on-rooftops"));
        api.send(GET, "/questions?size=10&page=1", candidate, null)
                .andExpect(jsonPath("$.items.length()").value(10))
                .andExpect(jsonPath("$.page").value(1));
        api.send(GET, "/questions?size=1000", candidate, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        api.send(GET, "/questions/steepest-climb", candidate, null)
                .andExpect(jsonPath("$.content.hints.length()").value(2));
    }

    @Test
    void onlyAdminsCanChangeTheCatalogue() throws Exception {
        api.send(POST, "/admin/questions", candidate, create(id, Map.of())).andExpect(status().isForbidden());
        api.send(GET, "/admin/questions", candidate, null).andExpect(status().isForbidden());
        api.send(POST, "/admin/questions", null, create(id, Map.of())).andExpect(status().isUnauthorized());
    }

    @Test
    void draftIsHiddenAndArchivedStaysReadable() throws Exception {
        api.send(POST, "/admin/questions", admin, create(id, Map.of("status", "DRAFT"))).andExpect(status().isCreated());
        api.send(GET, "/questions/" + id, candidate, null).andExpect(status().isNotFound());

        api.send(PUT, "/admin/questions/" + id, admin, question(Map.of("pattern", "New pattern")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contentVersion").value(2));
        api.send(POST, "/admin/questions/" + id + "/archive", admin, null)
                .andExpect(jsonPath("$.status").value("ARCHIVED"));
        api.send(GET, "/questions/" + id, candidate, null).andExpect(jsonPath("$.status").value("ARCHIVED"));
        api.send(GET, "/questions?search=" + id, candidate, null).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void likelyDuplicatesAreRefusedByTitleOrSource() throws Exception {
        String url = "https://example.com/" + id;
        api.send(POST, "/admin/questions", admin, create(id, Map.of("sourceType", "EXTERNAL", "sourceUrl", url)))
                .andExpect(status().isCreated());
        api.send(POST, "/admin/questions", admin, create(id + "-b", Map.of("title", "steepest -- CLIMB!")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LIKELY_DUPLICATE"));
        api.send(POST, "/admin/questions", admin, create(id + "-c", Map.of("title", "Other " + id, "sourceUrl", url)))
                .andExpect(status().isConflict());
    }

    @Test
    void theBankHoldsRealLinksForEveryTopicAndPriority() throws Exception {
        List<Question> should = catalog.activeQuestions(Priority.SHOULD);
        List<Question> extra = catalog.activeQuestions(Priority.EXTRA).stream()
                .filter(question -> question.getId().startsWith("lc-")).toList();
        assertThat(should).hasSize(13 * 15);
        assertThat(should.size() + extra.size()).isEqualTo(741);
        assertThat(Stream.concat(should.stream(), extra.stream())).allSatisfy(question -> {
            assertThat(question.content().sourceUrl())
                    .isEqualTo("https://leetcode.com/problems/" + question.getId().substring(3) + "/");
            assertThat(question.content().topicIds()).hasSize(1);
            assertThat(jdbc.queryForObject("SELECT normalized_title FROM questions WHERE id = ?", String.class,
                    question.getId())).isEqualTo(Question.normalizeTitle(question.content().title()));
        });
        api.send(GET, "/questions?priority=SHOULD&topic=graphs", candidate, null)
                .andExpect(jsonPath("$.totalItems").value(15))
                .andExpect(jsonPath("$.items[*].priority", everyItem(is("SHOULD"))));
    }

    @Test
    void starterQuestionsLinkToASimilarProblem() throws Exception {
        api.send(GET, "/questions/budget-pair", candidate, null)
                .andExpect(jsonPath("$.content.sourceType").value("ORIGINAL"))
                .andExpect(jsonPath("$.content.sourceUrl").value("https://leetcode.com/problems/two-sum/"));
    }

    @Test
    void sourceRulesAreEnforced() throws Exception {
        api.send(POST, "/admin/questions", admin, create(id, Map.of("sourceType", "EXTERNAL")))
                .andExpect(status().isBadRequest());
        api.send(POST, "/admin/questions", admin, create(id, Map.of("sourceUrl", "javascript:alert(1)")))
                .andExpect(status().isBadRequest());
        api.send(POST, "/admin/questions", admin, create(id, Map.of("topicIds", List.of("no-such-topic"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNKNOWN_TOPIC"));
    }

    @Test
    void importAddsEverythingOrNothing() throws Exception {
        api.send(POST, "/admin/questions/import", admin, Map.of("questions", List.of(
                        create(id, Map.of()), create(id + "-b", Map.of("title", "Steepest climb")))))
                .andExpect(status().isConflict());
        api.send(GET, "/questions/" + id, candidate, null).andExpect(status().isNotFound());

        api.send(POST, "/admin/questions/import", admin, Map.of("questions", List.of(
                        create(id, Map.of()), create(id + "-b", Map.of("title", "Second " + id)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));
    }

    @Test
    void prerequisiteCycleIsRefusedAndNothingChanges() throws Exception {
        api.send(PUT, "/admin/topics/arrays-strings/prerequisites", admin, Map.of("topicIds", List.of("graphs")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PREREQUISITE_CYCLE"));
        api.send(GET, "/topics/arrays-strings", candidate, null).andExpect(jsonPath("$.prerequisites").isEmpty());
    }

    @Test
    void adminsSeeDraftsAndFindSourcesToCheckAgain() throws Exception {
        api.send(POST, "/admin/questions", admin, create(id, Map.of("status", "DRAFT", "verifiedOn", "2001-01-01")))
                .andExpect(status().isCreated());
        api.send(GET, "/admin/questions/" + id, admin, null).andExpect(jsonPath("$.status").value("DRAFT"));
        api.send(GET, "/admin/questions/" + id, candidate, null).andExpect(status().isForbidden());
        api.send(GET, "/admin/questions/no-such-question", admin, null).andExpect(status().isNotFound());
        api.send(GET, "/admin/questions?checkedBefore=2001-01-02&size=100", admin, null)
                .andExpect(jsonPath("$.items[*].id", hasItem(id)))
                .andExpect(jsonPath("$.items[*].verifiedOn", everyItem(is("2001-01-01"))));
        api.send(GET, "/admin/questions?checkedBefore=2001-01-01", admin, null)
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void anEditDoesNotOverwriteAnotherEditorsChange() throws Exception {
        api.send(POST, "/admin/questions", admin, create(id, Map.of())).andExpect(status().isCreated());
        api.send(PUT, "/admin/questions/" + id + "?version=1", admin, question(Map.of("pattern", "First")))
                .andExpect(status().isOk());
        api.send(PUT, "/admin/questions/" + id + "?version=1", admin, question(Map.of("pattern", "Second")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EDITED_MEANWHILE"));
        api.send(GET, "/questions/" + id, candidate, null).andExpect(jsonPath("$.content.pattern").value("First"));
    }

    @Test
    void topicIsSavedWithItsPrerequisitesOrNotAtAll() throws Exception {
        // Switched off, so that other tests do not see it.
        Map<String, Object> topic = new HashMap<>(Map.of("name", "Topic " + id, "description", "For a test.",
                "learnMinutes", 30, "position", 99, "active", false, "prerequisites", List.of("graphs")));
        api.send(POST, "/admin/topics", admin, Map.of("id", id, "topic", topic))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.prerequisites[0]").value("graphs"));
        api.send(GET, "/admin/topics", admin, null).andExpect(jsonPath("$[*].id", hasItem(id)));
        api.send(GET, "/admin/topics", candidate, null).andExpect(status().isForbidden());
        api.send(GET, "/topics", candidate, null).andExpect(jsonPath("$[*].id", not(hasItem(id))));

        topic.put("name", "Renamed");
        topic.put("prerequisites", List.of(id));
        api.send(PUT, "/admin/topics/" + id, admin, topic)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PREREQUISITE_CYCLE"));
        assertThat(jdbc.queryForObject("SELECT name FROM topics WHERE id = ?", String.class, id))
                .isEqualTo("Topic " + id);

        topic.remove("prerequisites");
        api.send(PUT, "/admin/topics/" + id, admin, topic)
                .andExpect(jsonPath("$.name").value("Renamed"))
                .andExpect(jsonPath("$.prerequisites[0]").value("graphs"));
        api.send(PUT, "/admin/topics/no-such-topic", admin, topic).andExpect(status().isNotFound());
    }

    @Test
    void candidateRatesTopicsAndUnknownOnesAreRefused() throws Exception {
        api.send(PUT, "/me/topics", candidate, Map.of("ratings", Map.of("graphs", "WEAK", "hashing", "COMPLETED")))
                .andExpect(status().isOk());
        api.send(PUT, "/me/topics", candidate, Map.of("ratings", Map.of("graphs", "COMFORTABLE")))
                .andExpect(status().isOk());
        api.send(GET, "/me/topics", candidate, null)
                .andExpect(jsonPath("$.ratings.graphs").value("COMFORTABLE"))
                .andExpect(jsonPath("$.ratings.hashing").doesNotExist());
        api.send(GET, "/me/topics", admin, null).andExpect(jsonPath("$.ratings").isEmpty());
        api.send(PUT, "/me/topics", candidate, Map.of("ratings", Map.of("juggling", "WEAK")))
                .andExpect(status().isBadRequest());
    }

    private Map<String, Object> create(String questionId, Map<String, ?> changes) {
        return Map.of("id", questionId, "question", question(changes));
    }

    private Map<String, Object> question(Map<String, ?> changes) {
        Map<String, Object> question = new HashMap<>(Map.ofEntries(
                Map.entry("title", "Title " + id), Map.entry("statement", "Do the thing."),
                Map.entry("difficulty", "EASY"), Map.entry("topicIds", List.of("hashing", "arrays-strings")),
                Map.entry("pattern", "Counting"), Map.entry("hints", List.of("Count.")),
                Map.entry("estimatedMinutes", 15), Map.entry("reviewMinutes", 5),
                Map.entry("sourceType", "ORIGINAL"), Map.entry("attribution", "Test"),
                Map.entry("licence", "Test"), Map.entry("verifiedOn", "2026-01-01"), Map.entry("status", "ACTIVE")));
        question.putAll(changes);
        return question;
    }

    @Test
    void limitsExplanationAndEarlierQuestionAreKeptWithoutLoops() throws Exception {
        String first = id + "-first";
        String second = id + "-second";
        api.send(POST, "/admin/questions", admin, create(first, Map.of("title", first))).andExpect(status().isCreated());
        api.send(POST, "/admin/questions", admin, create(second, Map.of("title", second, "inputLimits", "Up to 1000 numbers",
                        "editorialUrl", "https://example.com/explained", "prerequisiteQuestionId", first)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content.inputLimits").value("Up to 1000 numbers"))
                .andExpect(jsonPath("$.content.editorialUrl").value("https://example.com/explained"))
                .andExpect(jsonPath("$.content.prerequisiteQuestionId").value(first));
        api.send(PUT, "/admin/questions/" + first, admin, question(Map.of("title", first, "prerequisiteQuestionId", second)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PREREQUISITE_CYCLE"));
        api.send(PUT, "/admin/questions/" + first, admin, question(Map.of("title", first, "prerequisiteQuestionId", "nope")))
                .andExpect(jsonPath("$.code").value("UNKNOWN_QUESTION"));
        api.send(PUT, "/admin/questions/" + first, admin,
                question(Map.of("title", first, "editorialUrl", "javascript:alert(1)"))).andExpect(status().isBadRequest());
    }
}
