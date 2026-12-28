package com.preppilot.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.preppilot.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class FoundationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;

    @Test
    void migratesAnEmptyDatabase() {
        assertThat(flyway.info().applied()).isNotEmpty();
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void databaseItselfRejectsAnEmailThatIsNotLowerCase() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO users VALUES
                (gen_random_uuid(), 'Mixed@Example.com', 'M', 'x', 'CANDIDATE', 'ACTIVE', now(), now(), 0)
                """)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void readinessIsPublicAndHidesDetails() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "CANDIDATE")
    void metricsAndAdminRoutesNeedTheAdminRole() throws Exception {
        mvc.perform(get("/actuator/metrics")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/topics")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void unknownRouteUsesTheStandardErrorBody() throws Exception {
        mvc.perform(get("/api/v1/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/v1/nope"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.correlationId").exists());
    }

    @Test
    void aBodyOverOneMegabyteIsRefused() throws Exception {
        byte[] tooLong = new byte[1024 * 1024 + 1];
        mvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(tooLong))
                .andExpect(status().isContentTooLarge()).andExpect(jsonPath("$.code").value("BODY_TOO_LARGE"));
    }

    @Test
    void keepsASafeCorrelationIdAndReplacesAnUnsafeOne() throws Exception {
        mvc.perform(get("/actuator/health").header("X-Correlation-Id", "client-id-12345"))
                .andExpect(header().string("X-Correlation-Id", "client-id-12345"));
        mvc.perform(get("/actuator/health").header("X-Correlation-Id", "bad id\tforged"))
                .andExpect(header().string("X-Correlation-Id", matchesPattern("[0-9a-f-]{36}")));
    }
}
