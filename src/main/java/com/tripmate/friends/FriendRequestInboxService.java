package com.tripmate.friends;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FriendRequestInboxService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;

    public FriendRequestInboxService(JdbcTemplate jdbc, AuthService auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }

    public List<FriendResponses.InboxItem> list(Long userId, String readStatus, String handledStatus) {
        auth.me(userId);
        String read = normalizeFilter(readStatus, "read", "UNREAD", "READ");
        String handled = normalizeFilter(handledStatus, "handled", "PENDING", "HANDLED");
        StringBuilder sql = new StringBuilder("""
                SELECT n.id AS notification_id, n.type, n.friend_request_id, n.actor_id, n.created_at,
                       n.read_at, n.handled_at, f.status AS request_status,
                       u.username, u.nickname, u.avatar_url
                FROM notifications n
                JOIN friends f ON f.id = n.friend_request_id
                JOIN users u ON u.id = n.actor_id
                WHERE n.recipient_id = ?
                """);
        if (read != null) {
            sql.append("READ".equals(read) ? " AND n.read_at IS NOT NULL" : " AND n.read_at IS NULL");
        }
        if (handled != null) {
            sql.append("HANDLED".equals(handled) ? " AND n.handled_at IS NOT NULL" : " AND n.handled_at IS NULL");
        }
        return jdbc.query(sql.append(" ORDER BY n.created_at DESC, n.id DESC").toString(), this::map, userId);
    }

    public FriendResponses.NotificationCounts counts(Long userId) {
        auth.me(userId);
        return jdbc.queryForObject("""
                SELECT count(*) FILTER (WHERE read_at IS NULL) AS unread_count,
                       count(*) FILTER (WHERE handled_at IS NULL) AS unhandled_count
                FROM notifications WHERE recipient_id = ?
                """, (rs, rowNum) -> new FriendResponses.NotificationCounts(
                rs.getLong("unread_count"), rs.getLong("unhandled_count")), userId);
    }

    @Transactional
    public FriendResponses.InboxItem markRead(Long userId, Long notificationId) {
        auth.me(userId);
        int updated = jdbc.update("""
                UPDATE notifications SET read_at = COALESCE(read_at, CURRENT_TIMESTAMP)
                WHERE id = ? AND recipient_id = ?
                """, notificationId, userId);
        if (updated == 0) {
            throw unavailable();
        }
        return jdbc.query("""
                SELECT n.id AS notification_id, n.type, n.friend_request_id, n.actor_id, n.created_at,
                       n.read_at, n.handled_at, f.status AS request_status,
                       u.username, u.nickname, u.avatar_url
                FROM notifications n
                JOIN friends f ON f.id = n.friend_request_id
                JOIN users u ON u.id = n.actor_id
                WHERE n.id = ? AND n.recipient_id = ?
                """, this::map, notificationId, userId).stream().findFirst().orElseThrow(this::unavailable);
    }

    private String normalizeFilter(String value, String name, String first, String second) {
        String normalized = value == null || value.isBlank() ? null : value.strip().toUpperCase(Locale.ROOT);
        if (normalized != null && !List.of("ALL", first, second).contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_NOTIFICATION_FILTER", "通知" + name + "筛选值无效");
        }
        return "ALL".equals(normalized) ? null : normalized;
    }

    private FriendResponses.InboxItem map(ResultSet rs, int rowNum) throws SQLException {
        return new FriendResponses.InboxItem(rs.getLong("notification_id"), rs.getString("type"), rs.getLong("friend_request_id"),
                rs.getLong("actor_id"), rs.getString("username"), rs.getString("nickname"), rs.getString("avatar_url"),
                rs.getString("request_status"), instant(rs.getTimestamp("created_at")),
                instant(rs.getTimestamp("read_at")), instant(rs.getTimestamp("handled_at")));
    }

    private ApiException unavailable() {
        return new ApiException(HttpStatus.CONFLICT, "NOTIFICATION_UNAVAILABLE", "通知不存在或无权操作");
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
