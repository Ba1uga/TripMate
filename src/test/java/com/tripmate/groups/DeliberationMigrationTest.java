package com.tripmate.groups;

import static org.junit.jupiter.api.Assertions.assertTrue;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class DeliberationMigrationTest {
    @Test
    void migrationDefinesUnifiedDeliberationModel() throws Exception {
        String sql = new String(new ClassPathResource("db/migration/V10__deliberation_foundation.sql").getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        for (String table : new String[]{"deliberations", "deliberation_sessions", "deliberation_topics", "deliberation_topic_versions", "deliberation_votes", "deliberation_audits"}) {
            assertTrue(sql.contains("CREATE TABLE " + table), table);
        }
        assertTrue(sql.contains("UNIQUE(topic_id,version_no)"));
        assertTrue(sql.contains("CHECK(choice IN ('FOR','AGAINST','ABSTAIN'))"));
        assertTrue(sql.contains("is_confirmed BOOLEAN NOT NULL DEFAULT FALSE"));
        assertTrue(sql.contains("CREATE INDEX idx_deliberation_votes_version"));
    }

    @Test
    void migrationDefinesDiscussionClientIdempotencyConstraint() throws Exception {
        String sql = new String(new ClassPathResource("db/migration/V8__discussion_message_idempotency.sql")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(sql.contains("ADD COLUMN client_message_id VARCHAR(100)"));
        assertTrue(sql.contains("UNIQUE (group_id, sender_id, client_message_id)"));
    }
}
