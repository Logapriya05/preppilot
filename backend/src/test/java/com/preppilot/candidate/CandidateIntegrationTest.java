package com.preppilot.candidate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import jakarta.servlet.http.Cookie;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class CandidateIntegrationTest {
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Kolkata"));

    @Autowired TestApi api;
    Cookie asha;

    @BeforeEach
    void signIn() throws Exception {
        asha = api.newAccount();
    }

    @Test
    void savesAndReadsBackTheGoal() throws Exception {
        api.send(GET, "/me/profile", asha, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_NOT_SET"));
        api.send(PUT, "/me/profile", asha, goal(Map.of())).andExpect(status().isOk());
        api.send(PUT, "/me/profile", asha, goal(Map.of("targetRole", "C++ / Systems Engineer")))
                .andExpect(status().isOk());
        api.send(GET, "/me/profile", asha, null)
                .andExpect(jsonPath("$.targetRole").value("C++ / Systems Engineer"))
                .andExpect(jsonPath("$.targetDate").value(TODAY.plusDays(49).toString()))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"));
    }

    @ParameterizedTest
    @CsvSource({
        "experienceYears, 3, EXPERIENCE_MISMATCH",
        "timezone, Mars/Base, UNKNOWN_TIMEZONE",
        "timezone, +05:30, UNKNOWN_TIMEZONE",
        "targetRole, <script>, VALIDATION_FAILED",
        "selfRatedLevel, WIZARD, BAD_REQUEST",
    })
    void refusesABadGoal(String field, String value, String code) throws Exception {
        api.send(PUT, "/me/profile", asha, goal(Map.of(field, value)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void refusesReversedPassedAndVeryDistantDates() throws Exception {
        expectDates(TODAY.plusDays(5), TODAY.plusDays(4), "DATES_REVERSED");
        expectDates(TODAY.minusDays(9), TODAY.minusDays(1), "TARGET_DATE_PASSED");
        expectDates(TODAY, TODAY.plusDays(731), "PLAN_TOO_LONG");
        api.send(PUT, "/me/profile", asha, goal(Map.of("startDate", TODAY, "targetDate", TODAY)))
                .andExpect(status().isOk());
    }

    @Test
    void preferencesStartFromDefaultsAndKeepHardWithinTheTotal() throws Exception {
        api.send(GET, "/me/preferences", asha, null)
                .andExpect(jsonPath("$.difficultyPolicy").value("BALANCED"))
                .andExpect(jsonPath("$.dailyQuestionTarget").value(3));
        api.send(PUT, "/me/preferences", asha, preferences(2, 3))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TOO_MANY_HARD"));
        api.send(PUT, "/me/preferences", asha, preferences(4, 2)).andExpect(status().isOk());
        api.send(GET, "/me/preferences", asha, null).andExpect(jsonPath("$.maxHardPerDay").value(2));
    }

    @Test
    void weekNeedsAllSevenDaysWithinBounds() throws Exception {
        api.send(PUT, "/me/availability", asha, Map.of("minutes", Map.of("MONDAY", 60)))
                .andExpect(status().isBadRequest());
        api.send(PUT, "/me/availability", asha, week(721, 0)).andExpect(status().isBadRequest());
        api.send(PUT, "/me/availability", asha, week(-1, 0)).andExpect(status().isBadRequest());
        api.send(PUT, "/me/availability", asha, week(120, 240))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutes.MONDAY").value(120))
                .andExpect(jsonPath("$.minutes.SUNDAY").value(240));
    }

    @Test
    void setupCountsTheTimeLeftAndWarnsAboutACrowdedDay() throws Exception {
        api.send(GET, "/me/setup", asha, null).andExpect(jsonPath("$.goalSet").value(false));
        api.send(PUT, "/me/profile", asha, goal(Map.of())).andExpect(status().isOk());
        api.send(PUT, "/me/availability", asha, week(240, 240)).andExpect(status().isOk());
        addDayOff(asha, TODAY.plusDays(3)).andExpect(status().isCreated());

        api.send(GET, "/me/setup", asha, null)
                .andExpect(jsonPath("$.goalSet").value(true))
                .andExpect(jsonPath("$.studyDays").value(49))
                .andExpect(jsonPath("$.totalMinutes").value(49 * 240))
                .andExpect(jsonPath("$.crowdedDay").isEmpty());

        api.send(PUT, "/me/preferences", asha, preferences(9, 1)).andExpect(status().isOk());
        api.send(GET, "/me/setup", asha, null)
                .andExpect(jsonPath("$.crowdedDay.availableMinutes").value(240))
                .andExpect(jsonPath("$.crowdedDay.questions").value(9));
    }

    @Test
    void sameDateCannotBeListedTwice() throws Exception {
        addDayOff(asha, TODAY.plusDays(1)).andExpect(status().isCreated());
        addDayOff(asha, TODAY.plusDays(1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DATE_ALREADY_LISTED"));
    }

    @Test
    void oneCandidateCannotSeeOrRemoveAnothersData() throws Exception {
        api.send(PUT, "/me/profile", asha, goal(Map.of())).andExpect(status().isOk());
        String created = addDayOff(asha, TODAY.plusDays(1)).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(created, "$.id");
        Cookie ravi = api.newAccount();

        api.send(GET, "/me/profile", ravi, null).andExpect(status().isNotFound());
        api.send(GET, "/me/availability", ravi, null).andExpect(jsonPath("$.exceptions").isEmpty());
        api.send(DELETE, "/me/availability/exceptions/" + id, ravi, null).andExpect(status().isNotFound());
        api.send(GET, "/me/availability", asha, null).andExpect(jsonPath("$.exceptions[0].id").value(id));

        api.send(DELETE, "/me/availability/exceptions/" + id, asha, null).andExpect(status().isNoContent());
        api.send(GET, "/me/availability", asha, null).andExpect(jsonPath("$.exceptions").isEmpty());
    }

    @Test
    void everythingNeedsASession() throws Exception {
        for (String path : new String[] {"/me/profile", "/me/preferences", "/me/availability", "/me/setup"}) {
            assertThat(api.send(GET, path, null, null).andReturn().getResponse().getStatus()).isEqualTo(401);
        }
    }

    private void expectDates(LocalDate start, LocalDate target, String code) throws Exception {
        api.send(PUT, "/me/profile", asha, goal(Map.of("startDate", start, "targetDate", target)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(code));
    }

    private ResultActions addDayOff(Cookie who, LocalDate date) throws Exception {
        return api.send(POST, "/me/availability/exceptions", who,
                Map.of("date", date, "availableMinutes", 0, "reason", "Family event"));
    }

    private static Map<String, Object> goal(Map<String, ?> changes) {
        Map<String, Object> goal = new HashMap<>(Map.of(
                "candidateType", "FRESHER",
                "experienceYears", 0,
                "targetRole", "SDE-1",
                "language", "Java",
                "selfRatedLevel", "BEGINNER",
                "interviewedBefore", false,
                "startDate", TODAY,
                "targetDate", TODAY.plusDays(49),
                "timezone", "Asia/Kolkata"));
        goal.putAll(changes);
        return goal;
    }

    private static Map<String, Object> preferences(int daily, int hard) {
        return Map.of("difficultyPolicy", "STRETCH", "revisionPolicy", "FREQUENT", "includeAssessments", true,
                "dailyQuestionTarget", daily, "maxHardPerDay", hard);
    }

    private static Map<String, Object> week(int weekday, int weekend) {
        Map<String, Integer> minutes = new HashMap<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            minutes.put(day.name(), day.getValue() > 5 ? weekend : weekday);
        }
        return Map.of("minutes", minutes);
    }
}
