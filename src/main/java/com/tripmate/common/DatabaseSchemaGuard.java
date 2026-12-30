package com.tripmate.common;

import java.sql.DatabaseMetaData;
import java.util.Map;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Defensive compatibility guard for databases created before the verified-contact migration.
 * Flyway remains the source of truth; this idempotent check prevents an old local database
 * from making registration fail with an opaque 500 when its migration history is incomplete.
 */
@Component
public class DatabaseSchemaGuard implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DatabaseSchemaGuard.class);

    private final JdbcTemplate jdbc;
    private final DataSource dataSource;

    public DatabaseSchemaGuard(JdbcTemplate jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbc.execute("ALTER TABLE public.users ADD COLUMN IF NOT EXISTS verified_at TIMESTAMPTZ");
            Map<String, Object> state = jdbc.queryForMap("""
                    SELECT current_database() AS database_name,
                           current_schema() AS schema_name,
                           to_regclass('public.users') IS NOT NULL AS users_table,
                           EXISTS (
                               SELECT 1
                               FROM information_schema.columns
                               WHERE table_schema = 'public'
                                 AND table_name = 'users'
                                 AND column_name = 'verified_at'
                           ) AS verified_at_column
                    """);
            log.info("Database schema check: database={}, schema={}, usersTable={}, verifiedAtColumn={}",
                    state.get("database_name"), state.get("schema_name"),
                    state.get("users_table"), state.get("verified_at_column"));
            if (!Boolean.TRUE.equals(state.get("users_table"))
                    || !Boolean.TRUE.equals(state.get("verified_at_column"))) {
                throw new IllegalStateException("TripMate schema is incomplete: public.users.verified_at is missing");
            }
            logDatabaseIdentity();
        } catch (Exception exception) {
            log.error("TripMate database schema check failed; registration may not work", exception);
        }
    }

    private void logDatabaseIdentity() {
        try {
            try (var connection = dataSource.getConnection()) {
                DatabaseMetaData metadata = connection.getMetaData();
                log.info("Database connection: url={}, user={}, product={}",
                        metadata.getURL(), metadata.getUserName(), metadata.getDatabaseProductName());
            }
        } catch (Exception exception) {
            log.warn("Unable to read database connection metadata", exception);
        }
    }
}
