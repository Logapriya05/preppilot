package com.preppilot.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class AuthIntegrationTest {
    private static final String PASSWORD = "correct-horse-9";
    private static final String SESSION = "PREPPILOT_SESSION";

    @Autowired MockMvc mvc;
    @Autowired TestApi api;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM spring_session");
        jdbc.update("DELETE FROM users");
    }

    @Test
    void registeringSignsInAndNeverReturnsOrStoresThePlainPassword() throws Exception {
        MockHttpServletResponse response = api.register("Asha@Example.com", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.role").value("CANDIDATE"))
                .andExpect(cookie().httpOnly(SESSION, true))
                .andExpect(cookie().secure(SESSION, true))
                .andReturn().getResponse();

        assertThat(response.getContentAsString()).doesNotContainIgnoringCase("password");
        assertThat(jdbc.queryForObject("SELECT password_hash FROM users", String.class)).startsWith("$2a$12$");
        mvc.perform(get("/api/v1/me").cookie(response.getCookie(SESSION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Asha"));
    }

    @Test
    void duplicateEmailIsAConflictWhateverItsCase() throws Exception {
        api.register("asha@example.com", PASSWORD).andExpect(status().isCreated());
        api.register("ASHA@example.com", PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void simultaneousRegistrationsCreateOneAccount() throws Exception {
        Callable<Integer> attempt =
                () -> api.register("race@example.com", PASSWORD).andReturn().getResponse().getStatus();
        try (var pool = Executors.newFixedThreadPool(4)) {
            List<Integer> statuses = pool.invokeAll(List.of(attempt, attempt, attempt, attempt)).stream()
                    .map(AuthIntegrationTest::result)
                    .sorted()
                    .toList();
            assertThat(statuses).containsExactly(201, 409, 409, 409);
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(1);
    }

    @Test
    void invalidRegistrationNamesEachBadField() throws Exception {
        api.register("not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field=='email')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field=='password')]").exists());
    }

    @Test
    void passwordOverBcryptsByteLimitIsRefused() throws Exception {
        api.register("asha@example.com", "é".repeat(40))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_TOO_LONG"));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        api.register("asha@example.com", PASSWORD).andExpect(status().isCreated());
        for (String email : List.of("asha@example.com", "nobody@example.com")) {
            api.login(email, "wrong-password")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(cookie().doesNotExist(SESSION));
        }
    }

    @Test
    void disabledAccountCannotSignIn() throws Exception {
        api.register("asha@example.com", PASSWORD).andExpect(status().isCreated());
        jdbc.update("UPDATE users SET status = 'DISABLED'");
        api.login("asha@example.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void signingInAgainChangesTheSessionId() throws Exception {
        Cookie first = api.register("asha@example.com", PASSWORD).andReturn().getResponse().getCookie(SESSION);
        Cookie second = api.send(HttpMethod.POST, "/auth/login", first,
                        Map.of("email", "asha@example.com", "password", PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(SESSION);

        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        mvc.perform(get("/api/v1/me").cookie(first)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsTheSessionOnTheServer() throws Exception {
        Cookie session = api.register("asha@example.com", PASSWORD).andReturn().getResponse().getCookie(SESSION);
        mvc.perform(post("/api/v1/auth/logout").with(csrf()).cookie(session)).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/me").cookie(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class)).isZero();
    }

    @Test
    void writesWithoutACsrfTokenAreRefused() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void anonymousProfileRequestIsUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    private static <T> T result(Future<T> future) {
        try {
            return future.get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
