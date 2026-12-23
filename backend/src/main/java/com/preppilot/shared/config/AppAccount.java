package com.preppilot.shared.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Gives the app its own database account, which can use rows but not change tables. Only the migrations at startup
 * connect as the owner. Switched on where one owner account is all the host gives us; see deploy/free/start.sh.
 */
@Configuration
@ConditionalOnProperty("preppilot.app-account")
public class AppAccount {
    private static final String SAFE_NAME = "[a-z_]{1,40}";
    /** PostgreSQL takes no parameters in ALTER ROLE, so nothing that could end the text may pass. */
    private static final String SAFE_PASSWORD = "[A-Za-z0-9-]{20,100}";

    @Bean
    FlywayMigrationStrategy migrateThenGrant(@Value("${spring.datasource.username}") String name,
            @Value("${spring.datasource.password}") String password) {
        return flyway -> {
            flyway.migrate();
            grant(flyway.getConfiguration().getDataSource(), name, password);
        };
    }

    /** All or nothing, and safe to repeat at every start. */
    public static void grant(DataSource owner, String name, String password) {
        if (!name.matches(SAFE_NAME) || !password.matches(SAFE_PASSWORD)) {
            throw new IllegalArgumentException("The app's database account has an unusable name or password.");
        }
        try (Connection connection = owner.getConnection(); Statement sql = connection.createStatement()) {
            connection.setAutoCommit(false);
            // In one statement, because Neon refuses to create an account that has no password yet.
            sql.execute((exists(connection, name) ? "ALTER" : "CREATE") + " ROLE " + name + " LOGIN PASSWORD '" + password + "'");
            sql.execute("GRANT USAGE ON SCHEMA public TO " + name);
            sql.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO " + name);
            sql.execute("GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO " + name);
            sql.execute("REVOKE INSERT, UPDATE, DELETE ON flyway_schema_history FROM " + name);
            sql.execute("REVOKE UPDATE, DELETE ON audit_events FROM " + name);
            connection.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("The app's database account could not be prepared: " + e.getSQLState(), e);
        }
    }

    private static boolean exists(Connection connection, String name) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT 1 FROM pg_roles WHERE rolname = ?")) {
            query.setString(1, name);
            try (ResultSet found = query.executeQuery()) {
                return found.next();
            }
        }
    }
}
