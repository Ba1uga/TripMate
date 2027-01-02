package com.tripmate.friends;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class FriendRequestNotificationMigrationTest {
    @Test
    void createsPerRequestNotificationsWithSeparateReadAndHandledTimestamps() throws Exception {
        String sql = new String(new ClassPathResource("db/migration/V14__friend_request_notifications.sql")
                .getInputStream().readAllBytes(), StandardCharsets.UTF_8);

        assertTrue(sql.contains("CREATE TABLE notifications"));
        assertTrue(sql.contains("type = 'FRIEND_REQUEST'"));
        assertTrue(sql.contains("read_at TIMESTAMPTZ"));
        assertTrue(sql.contains("handled_at TIMESTAMPTZ"));
        assertTrue(sql.contains("UNIQUE (friend_request_id)"));
        assertTrue(sql.contains("ON UPDATE CASCADE"));
        assertTrue(sql.contains("WHERE status = 'PENDING'"));
        assertTrue(sql.contains("idx_notifications_recipient_unread"));
        assertTrue(sql.contains("idx_notifications_recipient_unhandled"));
    }
}
