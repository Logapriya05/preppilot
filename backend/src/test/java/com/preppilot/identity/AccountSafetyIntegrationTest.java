package com.preppilot.identity;

import static com.preppilot.TestApi.PASSWORD;
import static com.preppilot.TestApi.SESSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import com.preppilot.TestMail;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class AccountSafetyIntegrationTest {
    private static final String NEW_PASSWORD = "battery-staple-7";

    @Autowired TestApi api;
    @Autowired TestMail mail;
    @Autowired JdbcTemplate jdbc;

    private final String email = UUID.randomUUID() + "@example.com";

    @Test
    void resetChangesThePasswordAndSignsOutEverywhere() throws Exception {
        Cookie session = registered();
        String token = requestToken();
        reset(token).andExpect(status().isNoContent());

        api.send(GET, "/me", session, null).andExpect(status().isUnauthorized());
        api.login(email, PASSWORD).andExpect(status().isUnauthorized());
        api.login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void linkWorksOnceEvenWhenUsedTwiceAtTheSameTime() throws Exception {
        registered();
        String token = requestToken();
        Callable<Integer> use = () -> reset(token).andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(3)) {
            var results = pool.invokeAll(List.of(use, use, use));
            List<Integer> statuses = new ArrayList<>();
            for (var result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsExactlyInAnyOrder(204, 400, 400);
        }
    }

    @Test
    void expiredReplacedAndMadeUpLinksAreRefused() throws Exception {
        registered();
        String first = requestToken();
        String second = requestToken();
        reset(first).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("RESET_LINK_INVALID"));
        jdbc.update("""
                UPDATE password_reset_tokens SET expires_at = now() - interval '1 second'
                WHERE user_id = (SELECT id FROM users WHERE email = ?)""", email);
        reset(second).andExpect(status().isBadRequest());
        reset("made-up").andExpect(status().isBadRequest());
        api.login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void onlyAHashOfTheTokenIsStored() throws Exception {
        registered();
        String token = requestToken();
        assertThat(jdbc.queryForList("SELECT token_hash FROM password_reset_tokens", String.class))
                .isNotEmpty()
                .noneMatch(stored -> stored.contains(token));
    }

    @Test
    void unknownEmailGetsTheSameAnswerAndNoMail() throws Exception {
        forgot("nobody-" + email).andExpect(status().isAccepted()).andExpect(content().string(""));
        assertThat(mail.next(500)).isNull();
    }

    @Test
    void repeatedSignInAttemptsAreStoppedForThatAddressOnly() throws Exception {
        registered();
        Map<String, String> wrong = Map.of("email", email, "password", "wrong-password");
        for (int i = 0; i < 10; i++) {
            api.sendFrom("192.0.2.1", POST, "/auth/login", null, wrong).andExpect(status().isUnauthorized());
        }
        api.sendFrom("192.0.2.1", POST, "/auth/login", null, wrong)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
        api.login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void renamesTheAccount() throws Exception {
        Cookie session = registered();
        api.send(PUT, "/me", session, Map.of("displayName", "  Asha R  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Asha R"));
        api.send(PUT, "/me", session, Map.of("displayName", " ")).andExpect(status().isBadRequest());
    }

    @Test
    void deletionNeedsThePasswordThenErasesTheAccountAndItsData() throws Exception {
        Cookie session = registered();
        Cookie otherDevice = api.login(email, PASSWORD).andReturn().getResponse().getCookie(SESSION);
        api.send(PUT, "/me/preferences", session, Map.of("difficultyPolicy", "GENTLE", "revisionPolicy", "LIGHT",
                "includeAssessments", false, "dailyQuestionTarget", 2, "maxHardPerDay", 0)).andExpect(status().isOk());
        UUID id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, email);

        api.send(POST, "/me/deletion", session, Map.of("password", "wrong-password"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("WRONG_PASSWORD"));
        api.send(POST, "/me/deletion", session, Map.of("password", PASSWORD)).andExpect(status().isNoContent());

        api.send(GET, "/me", session, null).andExpect(status().isUnauthorized());
        api.send(GET, "/me", otherDevice, null).andExpect(status().isUnauthorized());
        assertThat(count("users WHERE id = ?", id)).isZero();
        assertThat(count("candidate_preferences WHERE user_id = ?", id)).isZero();
        assertThat(count("spring_session WHERE principal_name = ?", email)).isZero();
    }

    private Cookie registered() throws Exception {
        return api.register(email, PASSWORD).andReturn().getResponse().getCookie(SESSION);
    }

    private ResultActions forgot(String address) throws Exception {
        return api.send(POST, "/auth/password/forgot", null, Map.of("email", address));
    }

    private String requestToken() throws Exception {
        forgot(email).andExpect(status().isAccepted());
        TestMail.Sent sent = mail.next(5_000);
        assertThat(sent).isNotNull();
        assertThat(sent.email()).isEqualTo(email);
        return sent.token();
    }

    private ResultActions reset(String token) throws Exception {
        return api.send(POST, "/auth/password/reset", null, Map.of("token", token, "password", NEW_PASSWORD));
    }

    private int count(String from, Object argument) {
        return jdbc.queryForObject("SELECT count(*) FROM " + from, Integer.class, argument);
    }
}
