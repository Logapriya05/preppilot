package com.preppilot.planning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Half an hour before midnight in UTC, in the night in which clocks in London go forward. */
@IntegrationTest
class DatesIntegrationTest {
    @TestConfiguration
    static class FixedTime {
        @Bean
        @Primary
        Clock fixed() {
            return Clock.fixed(Instant.parse("2027-03-27T23:30:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired TestApi api;

    @Test
    void todayIsTheCandidatesOwnDay() throws Exception {
        assertThat(firstDay("Asia/Kolkata")).isEqualTo("2027-03-28");
        assertThat(firstDay("Europe/London")).isEqualTo("2027-03-27");
        assertThat(firstDay("America/New_York")).isEqualTo("2027-03-27");
    }

    @Test
    void theNightTheClocksChangeNeitherAddsNorLosesADay() throws Exception {
        Cookie asha = candidate("Europe/London");
        assertThat(api.<Integer>read(POST, "/plans/feasibility", asha, null, "$.availableMinutes")).isEqualTo(30 * 240);
        api.send(POST, "/plans", asha, Map.of("acceptTradeoffs", true, "replaceCurrent", false))
                .andExpect(status().isCreated());
        String plan = api.read(GET, "/plans/active", asha, null, "$.id");
        List<Map<String, Object>> tasks = api.read(GET, "/plans/" + plan + "/tasks", asha, null, "$");
        Map<Object, Integer> minutes = tasks.stream().collect(Collectors.groupingBy(task -> task.get("date"),
                Collectors.summingInt(task -> (Integer) task.get("estimatedMinutes"))));
        assertThat(minutes).containsKeys("2027-03-27", "2027-03-28", "2027-03-29");
        assertThat(minutes.values()).allMatch(total -> total <= 240);
    }

    @Test
    void aResultCountsOnTheDayTheCandidateSaw() throws Exception {
        Cookie asha = candidate("Asia/Kolkata");
        api.send(POST, "/attempts", asha, Map.of("requestId", UUID.randomUUID(), "questionId", "budget-pair",
                "outcome", "UNSOLVED", "hintsUsed", 0)).andExpect(status().isCreated());
        List<Map<String, Object>> days = api.read(GET, "/analytics/trends", asha, null, "$.days");
        assertThat(days).hasSize(14);
        assertThat(days.getLast()).containsEntry("date", "2027-03-28").containsEntry("attempts", 1)
                .containsEntry("solved", 0);
    }

    private String firstDay(String zone) throws Exception {
        return api.read(POST, "/plans/feasibility", candidate(zone), null, "$.from");
    }

    private Cookie candidate(String zone) throws Exception {
        Cookie who = api.newAccount();
        Map<String, Object> goal = new HashMap<>(Map.of("candidateType", "FRESHER", "experienceYears", 0, "targetRole",
                "SDE-1", "language", "Java", "selfRatedLevel", "BEGINNER", "interviewedBefore", false));
        goal.putAll(Map.of("startDate", "2027-03-20", "targetDate", "2027-04-25", "timezone", zone));
        api.send(PUT, "/me/profile", who, goal).andExpect(status().isOk());
        api.send(PUT, "/me/availability", who, Map.of("minutes", Arrays.stream(DayOfWeek.values())
                .collect(Collectors.toMap(DayOfWeek::name, day -> 240)))).andExpect(status().isOk());
        return who;
    }
}
