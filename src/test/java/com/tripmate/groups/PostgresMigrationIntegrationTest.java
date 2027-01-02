package com.tripmate.groups;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.Locale;
import java.util.Set;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Opt-in migration smoke test for an explicitly configured PostgreSQL database. */
@EnabledIfEnvironmentVariable(named = "TRIPMATE_PG_TEST_ENABLED", matches = "(?i)true")
class PostgresMigrationIntegrationTest {
    @Test
    void appliesAllMigrationsAgainstExplicitPostgresDatabase() throws Exception {
        String url = System.getenv("TRIPMATE_PG_TEST_URL");
        assumeTrue(url != null && !url.isBlank(), "TRIPMATE_PG_TEST_URL is required");
        String user = envOrDefault("TRIPMATE_PG_TEST_USER", "postgres");
        String password = envOrDefault("TRIPMATE_PG_TEST_PASSWORD", "");

        Flyway.configure().dataSource(url, user, password)
                .locations("classpath:db/migration").cleanDisabled(true).load().migrate();

        Set<String> expected = Set.of("users", "travel_groups", "group_members", "discussion_messages",
                "deliberations", "deliberation_sessions", "deliberation_topics",
                "deliberation_topic_versions", "deliberation_votes", "deliberation_audits");
        try (Connection connection = DriverManager.getConnection(url, user, password);
                ResultSet tables = connection.getMetaData().getTables(null, "public", "%", new String[]{"TABLE"})) {
            Set<String> actual = new java.util.HashSet<>();
            while (tables.next()) actual.add(tables.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
            for (String table : expected) assertTrue(actual.contains(table), "missing migrated table: " + table);
            try (var statement = connection.createStatement();
                    var result = statement.executeQuery("SELECT COUNT(*) FROM flyway_schema_history WHERE success")) {
                assertTrue(result.next());
                assertTrue(result.getInt(1) >= 12, "baseline versioned migrations should be applied");
            }
        }
    }

    private String envOrDefault(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
