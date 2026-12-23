package com.preppilot.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.preppilot.IntegrationTest;
import com.preppilot.TestApi;
import com.preppilot.shared.config.AppAccount;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@IntegrationTest
class AppAccountIntegrationTest {
    private static final String PASSWORD = "Pp-0123456789abcdef0123";

    @Autowired DataSource owner;
    @Autowired JdbcConnectionDetails database;
    @Autowired TestApi api;
    JdbcTemplate app;

    @BeforeEach
    void connect() {
        AppAccount.grant(owner, "preppilot_app", PASSWORD);
        AppAccount.grant(owner, "preppilot_app", PASSWORD); // Every start does this again.
        app = new JdbcTemplate(new DriverManagerDataSource(database.getJdbcUrl(), "preppilot_app", PASSWORD));
    }

    @Test
    void itUsesRowsButCannotChangeTables() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        api.register(email, TestApi.PASSWORD);
        assertThat(app.update("UPDATE users SET display_name = 'B' WHERE email = ?", email)).isEqualTo(1);
        for (String change : new String[] {"DROP TABLE users", "ALTER TABLE users ADD COLUMN x int", "CREATE TABLE x (i int)",
            "TRUNCATE plans", "CREATE ROLE other", "DELETE FROM flyway_schema_history"}) {
            assertThatThrownBy(() -> app.execute(change)).as(change).hasStackTraceContaining("ERROR:");
        }
    }

    @Test
    void theChangeHistoryCanOnlyGrow() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        api.register(email, TestApi.PASSWORD);
        assertThatThrownBy(() -> app.update("DELETE FROM audit_events")).hasStackTraceContaining("permission denied");
        assertThatThrownBy(() -> app.update("UPDATE audit_events SET subject = 'x'"))
                .hasStackTraceContaining("permission denied");
        // Deleting an account must still be able to empty the link to it.
        String id = app.queryForObject("SELECT id::text FROM users WHERE email = ?", String.class, email);
        assertThat(app.update("DELETE FROM users WHERE id = ?::uuid", id)).isEqualTo(1);
        assertThat(app.queryForObject("SELECT count(*) FROM audit_events WHERE subject = ? AND actor_id IS NULL",
                Integer.class, id)).isEqualTo(1);
    }

    @Test
    void anUnsafeNameOrPasswordIsRefused() {
        assertThatThrownBy(() -> AppAccount.grant(owner, "x; DROP TABLE users", PASSWORD))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AppAccount.grant(owner, "preppilot_app", "' SUPERUSER -- 0123456789"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageNotContaining("SUPERUSER");
    }
}
