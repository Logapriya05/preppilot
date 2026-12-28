package com.preppilot.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Reading more data must not take more queries. */
@IntegrationTest
class QueryCountIntegrationTest {
    @Autowired TestApi api;
    @Autowired EntityManagerFactory entities;

    @Test
    void theMainPagesNeedHardlyMoreQueriesForMoreData() throws Exception {
        Map<String, Long> small = queries(20, 1);
        Map<String, Long> large = queries(80, 12);
        // Questions load a hundred at a time, and the long plan holds more than a hundred.
        assertThat(large).allSatisfy((path, count) -> assertThat(count).as(path).isBetween(small.get(path), small.get(path) + 1));
        assertThat(large.values()).allMatch(count -> count <= 30);
    }

    private Map<String, Long> queries(int days, int attempts) throws Exception {
        Cookie who = api.newAccount();
        api.setUp(who, days, 240);
        String plan = api.read(POST, "/plans", who, Map.of("acceptTradeoffs", true, "replaceCurrent", false), "$.id");
        List<String> questions = api.read(GET, "/questions?size=" + attempts, who, null, "$.items[*].id");
        for (String question : questions) {
            api.send(POST, "/attempts", who, Map.of("requestId", UUID.randomUUID(), "questionId", question,
                    "outcome", "HINT_ASSISTED", "hintsUsed", 1)).andExpect(status().isCreated());
        }
        Map<String, Long> counts = new LinkedHashMap<>();
        Statistics statistics = entities.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        for (String path : List.of("/plans/{plan}/tasks", "/plans/{plan}/replan/suggestion", "/revision/due",
                "/analytics/overview", "/analytics/topics", "/attempts", "/questions?size=100")) {
            statistics.clear();
            api.send(GET, path.replace("{plan}", plan), who, null).andExpect(status().isOk());
            counts.put(path, statistics.getPrepareStatementCount());
        }
        statistics.setStatisticsEnabled(false);
        return counts;
    }
}
