package com.tripmate.friends;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FriendService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;

    public FriendService(JdbcTemplate jdbc, AuthService auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }

    public List<FriendResponses.Relationship> list(Long userId, String status) {
        auth.me(userId);
        return listRelationships(userId, normalizeStatus(status), null);
    }

    public List<FriendResponses.Relationship> listRequests(Long userId, String direction, String status) {
        auth.me(userId);
        String normalizedDirection = direction == null || direction.isBlank() ? null : direction.strip().toUpperCase(Locale.ROOT);
        if (normalizedDirection != null && !List.of("INCOMING", "OUTGOING").contains(normalizedDirection)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DIRECTION", "好友申请方向无效");
        }
        String normalizedStatus = normalizeStatus(status);
        return listRelationships(userId, normalizedStatus == null ? "PENDING" : normalizedStatus, normalizedDirection);
    }

    private static String normalizeStatus(String status) {
        String normalized = status == null || status.isBlank() ? null : status.strip().toUpperCase(Locale.ROOT);
        if (normalized != null && !List.of("PENDING", "ACCEPTED", "REJECTED").contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "好友关系状态无效");
        }
        return normalized;
    }

    private List<FriendResponses.Relationship> listRelationships(Long userId, String status, String direction) {
        String sql = """
                SELECT f.id, f.requester_id, f.addressee_id, f.status, f.created_at, f.responded_at,
                       u.id AS user_id, u.username, u.nickname, u.avatar_url,
                       COALESCE(p.status = 'ONLINE' AND p.last_seen_at > CURRENT_TIMESTAMP - INTERVAL '5 minutes', false) AS online,
                       COALESCE(fr.remark, '') AS remark
                 FROM friends f JOIN users u ON u.id = CASE WHEN f.requester_id = ? THEN f.addressee_id ELSE f.requester_id END
                 LEFT JOIN user_presence p ON p.user_id = u.id
                 LEFT JOIN friend_remarks fr ON fr.owner_user_id = ? AND fr.friend_user_id = u.id
                WHERE (f.requester_id = ? OR f.addressee_id = ?)
                """;
        List<Object> args = new ArrayList<>(List.of(userId, userId, userId, userId));
        if (status != null) {
            sql += " AND f.status = ?";
            args.add(status);
        }
        if (direction != null) {
            sql += "INCOMING".equals(direction) ? " AND f.addressee_id = ?" : " AND f.requester_id = ?";
            args.add(userId);
        }
        return jdbc.query(sql + " ORDER BY f.updated_at DESC, f.id DESC", this::mapRelationship, args.toArray());
    }

    public List<FriendResponses.UserMatch> search(Long userId, String query) {
        auth.me(userId);
        String keyword = query.strip();
        if (keyword.isEmpty() || keyword.length() > 50) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QUERY", "搜索关键词须为 1～50 个字符");
        }
        String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return jdbc.query("""
                SELECT u.id AS user_id, u.username, u.nickname, u.avatar_url,
                       f.id AS relationship_id, f.status, f.requester_id, f.addressee_id
                FROM users u LEFT JOIN friends f
                    ON LEAST(f.requester_id, f.addressee_id) = LEAST(?, u.id)
                   AND GREATEST(f.requester_id, f.addressee_id) = GREATEST(?, u.id)
                WHERE u.id <> ? AND u.status = 'ACTIVE'
                  AND (u.username ILIKE ? ESCAPE '!' OR u.nickname ILIKE ? ESCAPE '!')
                ORDER BY (lower(u.username) = lower(?)) DESC, lower(u.username), u.id
                LIMIT 20
                """, (rs, rowNum) -> new FriendResponses.UserMatch(rs.getLong("user_id"), rs.getString("username"),
                rs.getString("nickname"), rs.getString("avatar_url"), rs.getObject("relationship_id", Long.class),
                rs.getString("status"), rs.getObject("requester_id", Long.class), rs.getObject("addressee_id", Long.class)),
                userId, userId, userId, pattern, pattern, keyword);
    }

    @Transactional
    public FriendResponses.Relationship create(Long userId, FriendRequests.Create request) {
        auth.me(userId);
        Long targetId = request.userId();
        if (userId.equals(targetId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_FRIEND_SELF", "不能添加自己");
        }
        requireActiveUser(targetId);
        // A rejected pair may be reused, but a new ID prevents stale actions targeting the old request.
        Long id = jdbc.query("""
                INSERT INTO friends (requester_id, addressee_id) VALUES (?, ?)
                ON CONFLICT (LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id))
                DO UPDATE SET id = CASE WHEN friends.status = 'REJECTED' THEN EXCLUDED.id ELSE friends.id END,
                    requester_id = EXCLUDED.requester_id, addressee_id = EXCLUDED.addressee_id,
                    status = 'PENDING', responded_at = NULL,
                    created_at = CASE WHEN friends.status = 'REJECTED' THEN EXCLUDED.created_at ELSE friends.created_at END,
                    updated_at = CASE WHEN friends.status = 'REJECTED' THEN EXCLUDED.updated_at ELSE friends.updated_at END
                WHERE friends.status = 'REJECTED'
                   OR (friends.status = 'PENDING' AND friends.requester_id = EXCLUDED.requester_id)
                RETURNING id
                """, (rs, rowNum) -> rs.getLong("id"), userId, targetId).stream().findFirst()
                 .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "FRIEND_REQUEST_EXISTS", "好友申请或好友关系已存在"));
        jdbc.update("""
                INSERT INTO notifications (recipient_id, actor_id, type, friend_request_id)
                SELECT addressee_id, requester_id, 'FRIEND_REQUEST', id
                FROM friends WHERE id = ? AND status = 'PENDING'
                ON CONFLICT (friend_request_id) DO UPDATE
                SET recipient_id = EXCLUDED.recipient_id, actor_id = EXCLUDED.actor_id,
                    created_at = CASE WHEN notifications.handled_at IS NOT NULL
                        THEN EXCLUDED.created_at ELSE notifications.created_at END,
                    read_at = CASE WHEN notifications.handled_at IS NOT NULL THEN NULL ELSE notifications.read_at END,
                    handled_at = NULL
                """, id);
        return findForUser(id, userId);
    }

    @Transactional
    public FriendResponses.Relationship accept(Long userId, Long requestId) {
        return respond(userId, requestId, "ACCEPTED");
    }

    @Transactional
    public FriendResponses.Relationship reject(Long userId, Long requestId) {
        return respond(userId, requestId, "REJECTED");
    }

    private FriendResponses.Relationship respond(Long userId, Long requestId, String status) {
        auth.me(userId);
        String currentStatus = jdbc.query("""
                SELECT status FROM friends WHERE id = ? AND addressee_id = ? FOR UPDATE
                """, (rs, rowNum) -> rs.getString("status"), requestId, userId).stream().findFirst()
                .orElseThrow(this::requestUnavailable);
        if ("PENDING".equals(currentStatus)) {
            jdbc.update("""
                    UPDATE friends SET status = ?, responded_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
                    WHERE id = ? AND addressee_id = ? AND status = 'PENDING'
                    """, status, requestId, userId);
        } else if (!status.equals(currentStatus)) {
            throw requestUnavailable();
        }
        jdbc.update("""
                UPDATE notifications
                SET read_at = COALESCE(read_at, CURRENT_TIMESTAMP),
                    handled_at = COALESCE(handled_at, CURRENT_TIMESTAMP)
                WHERE friend_request_id = ? AND recipient_id = ?
                """, requestId, userId);
        FriendResponses.Relationship relationship = findForUser(requestId, userId);
        if (!userId.equals(relationship.addresseeId()) || !status.equals(relationship.status())) {
            throw requestUnavailable();
        }
        return relationship;
    }

    @Transactional
    public void cancel(Long userId, Long requestId) {
        auth.me(userId);
        jdbc.update("DELETE FROM friends WHERE id = ? AND requester_id = ? AND status = 'PENDING'",
                requestId, userId);
        ensureNotVisible(requestId, userId);
    }

    @Transactional
    public void remove(Long userId, Long relationshipId) {
        auth.me(userId);
        jdbc.update("DELETE FROM friends WHERE id = ? AND status = 'ACCEPTED' AND (requester_id = ? OR addressee_id = ?)",
                relationshipId, userId, userId);
        ensureNotVisible(relationshipId, userId);
    }

    @Transactional
    public FriendResponses.Relationship remark(Long userId, Long relationshipId, String value) {
        auth.me(userId);
        String remark = value == null ? "" : value.strip();
        if (remark.length() > 50 || remark.contains("\n") || remark.contains("\r") || remark.contains("<") || remark.contains(">")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REMARK", "好友备注最多50个字符且不能包含换行或HTML");
        }
        Long friendId = jdbc.queryForObject("SELECT CASE WHEN requester_id = ? THEN addressee_id ELSE requester_id END FROM friends WHERE id = ? AND status = 'ACCEPTED' AND (requester_id = ? OR addressee_id = ?)", Long.class, userId, relationshipId, userId, userId);
        if (remark.isEmpty()) jdbc.update("DELETE FROM friend_remarks WHERE owner_user_id = ? AND friend_user_id = ?", userId, friendId);
        else jdbc.update("INSERT INTO friend_remarks(owner_user_id, friend_user_id, remark) VALUES(?,?,?) ON CONFLICT(owner_user_id,friend_user_id) DO UPDATE SET remark=excluded.remark, updated_at=CURRENT_TIMESTAMP", userId, friendId, remark);
        return findForUser(relationshipId, userId);
    }

    private void ensureNotVisible(Long id, Long userId) {
        Boolean visible = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM friends WHERE id = ? AND (requester_id = ? OR addressee_id = ?))
                """, Boolean.class, id, userId, userId);
        if (Boolean.TRUE.equals(visible)) {
            throw requestUnavailable();
        }
    }

    private FriendResponses.Relationship findForUser(Long id, Long userId) {
        return jdbc.query("""
                SELECT f.id, f.requester_id, f.addressee_id, f.status, f.created_at, f.responded_at,
                        u.id AS user_id, u.username, u.nickname, u.avatar_url,
                        COALESCE(p.status = 'ONLINE' AND p.last_seen_at > CURRENT_TIMESTAMP - INTERVAL '5 minutes', false) AS online,
                        COALESCE(fr.remark, '') AS remark
                 FROM friends f JOIN users u ON u.id = CASE WHEN f.requester_id = ? THEN f.addressee_id ELSE f.requester_id END
                 LEFT JOIN user_presence p ON p.user_id = u.id
                 LEFT JOIN friend_remarks fr ON fr.owner_user_id = ? AND fr.friend_user_id = u.id
                WHERE f.id = ? AND (f.requester_id = ? OR f.addressee_id = ?)
                """, this::mapRelationship, userId, userId, id, userId, userId).stream().findFirst()
                .orElseThrow(this::requestUnavailable);
    }

    private void requireActiveUser(Long userId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ? AND status = 'ACTIVE'", Integer.class, userId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "目标用户不存在");
        }
    }

    private ApiException requestUnavailable() {
        return new ApiException(HttpStatus.CONFLICT, "FRIEND_REQUEST_UNAVAILABLE", "好友申请或关系不存在、状态不符或无权操作");
    }

    private FriendResponses.Relationship mapRelationship(ResultSet rs, int rowNum) throws SQLException {
        return new FriendResponses.Relationship(rs.getLong("id"), rs.getLong("user_id"), rs.getString("username"),
                rs.getString("nickname"), rs.getString("avatar_url"), rs.getString("status"), rs.getLong("requester_id"),
                rs.getLong("addressee_id"), instant(rs.getTimestamp("created_at")), instant(rs.getTimestamp("responded_at")), rs.getBoolean("online"), rs.getString("remark"));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

}
