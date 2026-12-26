package com.tripmate.friends;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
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
        String normalized = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (normalized != null && !List.of("PENDING", "ACCEPTED", "REJECTED").contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "好友关系状态无效");
        }
        String sql = """
                SELECT f.id, f.requester_id, f.addressee_id, f.status, f.created_at, f.responded_at,
                       u.id AS user_id, u.username, u.nickname, u.avatar_url
                FROM friends f JOIN users u ON u.id = CASE WHEN f.requester_id = ? THEN f.addressee_id ELSE f.requester_id END
                WHERE (f.requester_id = ? OR f.addressee_id = ?)
                """;
        if (normalized == null) {
            return jdbc.query(sql + " ORDER BY f.updated_at DESC, f.id DESC", this::mapRelationship,
                    userId, userId, userId);
        }
        return jdbc.query(sql + " AND f.status = ? ORDER BY f.updated_at DESC, f.id DESC", this::mapRelationship,
                userId, userId, userId, normalized);
    }

    @Transactional
    public FriendResponses.Relationship create(Long userId, FriendRequests.Create request) {
        auth.me(userId);
        Long targetId = request.userId();
        if (userId.equals(targetId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_FRIEND_SELF", "不能添加自己");
        }
        requireActiveUser(targetId);
        FriendRow existing = jdbc.query("""
                SELECT id, requester_id, addressee_id, status FROM friends
                WHERE LEAST(requester_id, addressee_id) = LEAST(?, ?)
                  AND GREATEST(requester_id, addressee_id) = GREATEST(?, ?)
                """, (rs, rowNum) -> new FriendRow(rs.getLong("id"), rs.getLong("requester_id"),
                rs.getLong("addressee_id"), rs.getString("status")), userId, targetId, userId, targetId)
                .stream().findFirst().orElse(null);
        if (existing != null && !"REJECTED".equals(existing.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "FRIEND_REQUEST_EXISTS", "好友申请或好友关系已存在");
        }
        try {
            if (existing == null) {
                Long id = jdbc.queryForObject(
                        "INSERT INTO friends (requester_id, addressee_id) VALUES (?, ?) RETURNING id",
                        Long.class, userId, targetId);
                return findForUser(id, userId);
            }
            jdbc.update("""
                    UPDATE friends SET requester_id = ?, addressee_id = ?, status = 'PENDING',
                           created_at = CURRENT_TIMESTAMP, responded_at = NULL, updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                    """, userId, targetId, existing.id());
            return findForUser(existing.id(), userId);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "FRIEND_REQUEST_EXISTS", "好友申请或好友关系已存在");
        }
    }

    @Transactional
    public FriendResponses.Relationship accept(Long userId, Long requestId) {
        auth.me(userId);
        int updated = jdbc.update("""
                UPDATE friends SET status = 'ACCEPTED', responded_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND addressee_id = ? AND status = 'PENDING'
                """, requestId, userId);
        if (updated == 0) {
            throw requestUnavailable(requestId, "好友申请不存在、已处理或无权操作");
        }
        return findForUser(requestId, userId);
    }

    @Transactional
    public FriendResponses.Relationship reject(Long userId, Long requestId) {
        auth.me(userId);
        int updated = jdbc.update("""
                UPDATE friends SET status = 'REJECTED', responded_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND addressee_id = ? AND status = 'PENDING'
                """, requestId, userId);
        if (updated == 0) {
            throw requestUnavailable(requestId, "好友申请不存在、已处理或无权操作");
        }
        return findForUser(requestId, userId);
    }

    @Transactional
    public void cancel(Long userId, Long requestId) {
        auth.me(userId);
        int updated = jdbc.update("DELETE FROM friends WHERE id = ? AND requester_id = ? AND status = 'PENDING'",
                requestId, userId);
        if (updated == 0) {
            throw requestUnavailable(requestId, "好友申请不存在、已处理或无权操作");
        }
    }

    private FriendResponses.Relationship findForUser(Long id, Long userId) {
        return jdbc.query("""
                SELECT f.id, f.requester_id, f.addressee_id, f.status, f.created_at, f.responded_at,
                       u.id AS user_id, u.username, u.nickname, u.avatar_url
                FROM friends f JOIN users u ON u.id = CASE WHEN f.requester_id = ? THEN f.addressee_id ELSE f.requester_id END
                WHERE f.id = ? AND (f.requester_id = ? OR f.addressee_id = ?)
                """, this::mapRelationship, userId, id, userId, userId).stream().findFirst()
                .orElseThrow(() -> requestUnavailable(id, "好友申请不存在"));
    }

    private void requireActiveUser(Long userId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ? AND status = 'ACTIVE'", Integer.class, userId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "目标用户不存在");
        }
    }

    private ApiException requestUnavailable(Long id, String message) {
        return new ApiException(HttpStatus.CONFLICT, "FRIEND_REQUEST_UNAVAILABLE", message);
    }

    private FriendResponses.Relationship mapRelationship(ResultSet rs, int rowNum) throws SQLException {
        return new FriendResponses.Relationship(rs.getLong("id"), rs.getLong("user_id"), rs.getString("username"),
                rs.getString("nickname"), rs.getString("avatar_url"), rs.getString("status"), rs.getLong("requester_id"),
                rs.getLong("addressee_id"), instant(rs.getTimestamp("created_at")), instant(rs.getTimestamp("responded_at")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private record FriendRow(Long id, Long requesterId, Long addresseeId, String status) {
    }
}
