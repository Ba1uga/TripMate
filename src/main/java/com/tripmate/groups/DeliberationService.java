package com.tripmate.groups;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.util.Locale;
import java.util.List;
import java.util.Set;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliberationService {
    private static final Set<String> DELIBERATION_STATUSES = Set.of("DRAFT", "OPEN", "CONCLUDED", "ARCHIVED");
    private static final Set<String> VOTE_CHOICES = Set.of("FOR", "AGAINST", "ABSTAIN");
    private final JdbcTemplate jdbc;
    private final AuthService auth;

    public DeliberationService(JdbcTemplate jdbc, AuthService auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }

    @Transactional
    public DeliberationResponses.Detail create(Long userId, Long groupId, DeliberationRequests.Create request) {
        auth.me(userId);
        requireMember(userId, groupId);
        requireActiveGroup(groupId);
        Long id = jdbc.queryForObject(
                "INSERT INTO deliberations(group_id,status,created_by) VALUES (?, 'DRAFT', ?) RETURNING id",
                Long.class, groupId, userId);
        Long sessionId = jdbc.queryForObject(
                "INSERT INTO deliberation_sessions(deliberation_id,started_by) VALUES (?,?) RETURNING id",
                Long.class, id, userId);
        jdbc.update("INSERT INTO deliberation_topics(session_id,topic_type,name,created_by) VALUES (?,?,?,?)",
                sessionId, normalizeTopicType(request.topicType()), request.topic().trim(), userId);
        audit(id, userId, "DELIBERATION", id, "CREATED");
        return get(userId, groupId, id);
    }

    public DeliberationResponses.Detail get(Long userId, Long groupId, Long deliberationId) {
        auth.me(userId);
        requireReadableMember(userId, groupId);
        try {
            return jdbc.queryForObject(
                    "SELECT d.id,d.group_id,d.status,COALESCE(t.name,''),d.created_by,d.updated_at "
                            + "FROM deliberations d "
                            + "LEFT JOIN deliberation_sessions s ON s.deliberation_id=d.id "
                            + "LEFT JOIN deliberation_topics t ON t.session_id=s.id "
                            + "WHERE d.id=? AND d.group_id=? ORDER BY t.id LIMIT 1",
                    (rs, rowNum) -> new DeliberationResponses.Detail(
                            rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                            rs.getLong(5), rs.getTimestamp(6).toInstant()),
                    deliberationId, groupId);
        } catch (EmptyResultDataAccessException ex) {
            throw notFound("协商不存在");
        }
    }

    public List<DeliberationResponses.Detail> list(Long userId, Long groupId) {
        auth.me(userId);
        requireReadableMember(userId, groupId);
        return jdbc.query("""
                SELECT d.id,d.group_id,d.status,COALESCE(t.name,''),d.created_by,d.updated_at
                FROM deliberations d
                LEFT JOIN LATERAL (
                    SELECT topic.name FROM deliberation_sessions session
                    JOIN deliberation_topics topic ON topic.session_id=session.id
                    WHERE session.deliberation_id=d.id ORDER BY topic.id LIMIT 1
                ) t ON TRUE
                WHERE d.group_id=? ORDER BY d.updated_at DESC,d.id DESC
                """, (rs, rowNum) -> new DeliberationResponses.Detail(
                rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getLong(5), rs.getTimestamp(6).toInstant()), groupId);
    }

    @Transactional
    public DeliberationResponses.Detail state(Long userId, Long groupId, Long deliberationId,
            DeliberationRequests.State request) {
        auth.me(userId);
        requireOwner(userId, groupId);
        requireActiveGroup(groupId);
        String target = normalize(request.status());
        if (!DELIBERATION_STATUSES.contains(target)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "状态无效");
        }
        String current = jdbc.query("SELECT status FROM deliberations WHERE id=? AND group_id=?",
                rs -> rs.next() ? rs.getString(1) : null, deliberationId, groupId);
        if (current == null) {
            throw notFound("协商不存在");
        }
        if (!current.equals(target) && !isAllowedTransition(current, target)) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION", "不允许的状态流转");
        }
        int updated = jdbc.update(
                "UPDATE deliberations SET status=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND group_id=?",
                target, deliberationId, groupId);
        if (updated != 1) {
            throw notFound("协商不存在");
        }
        if (!current.equals(target)) {
            audit(deliberationId, userId, "DELIBERATION", deliberationId, "STATE_CHANGED");
        }
        return get(userId, groupId, deliberationId);
    }

    @Transactional
    public DeliberationResponses.Item addVersion(Long userId, Long groupId, Long deliberationId,
            Long topicId, String content) {
        auth.me(userId);
        requireMember(userId, groupId);
        requireActiveGroup(groupId);
        requireTopicBelongsToDeliberation(groupId, deliberationId, topicId);
        Integer nextVersion = jdbc.queryForObject(
                "SELECT COALESCE(MAX(v.version_no),0)+1 FROM deliberation_topic_versions v WHERE v.topic_id=?",
                Integer.class, topicId);
        Long versionId = jdbc.queryForObject(
                "INSERT INTO deliberation_topic_versions(topic_id,version_no,content,created_by) "
                        + "VALUES (?,?,?::jsonb,?) RETURNING id",
                Long.class, topicId, nextVersion, content, userId);
        jdbc.update("UPDATE deliberation_topics SET status='OPEN' WHERE id=? AND status='RESOLVED'", topicId);
        audit(deliberationId, userId, "VERSION", versionId, "CREATED");
        return jdbc.queryForObject(
                "SELECT id,version_no,content::text,created_by,created_at "
                        + "FROM deliberation_topic_versions WHERE id=?",
                (rs, rowNum) -> new DeliberationResponses.Item(rs.getLong(1), rs.getInt(2), rs.getString(3),
                        rs.getLong(4), null, rs.getTimestamp(5).toInstant()), versionId);
    }

    @Transactional
    public DeliberationResponses.Item vote(Long userId, Long groupId, Long deliberationId,
            Long topicId, Long versionId, String choice) {
        auth.me(userId);
        requireMember(userId, groupId);
        requireActiveGroup(groupId);
        requireTopicAndVersionBelongToDeliberation(groupId, deliberationId, topicId, versionId);
        String normalizedChoice = normalize(choice);
        if (!VOTE_CHOICES.contains(normalizedChoice)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CHOICE", "投票选项无效");
        }
        jdbc.update("INSERT INTO deliberation_votes(topic_id,version_id,voter_id,choice) VALUES (?,?,?,?) "
                        + "ON CONFLICT(topic_id,voter_id) DO UPDATE SET version_id=EXCLUDED.version_id,choice=EXCLUDED.choice",
                topicId, versionId, userId, normalizedChoice);
        Long voteId = jdbc.queryForObject(
                "SELECT id FROM deliberation_votes WHERE topic_id=? AND voter_id=?",
                Long.class, topicId, userId);
        audit(deliberationId, userId, "VOTE", voteId, "CAST");
        return jdbc.queryForObject(
                "SELECT id,voter_id,choice,created_at FROM deliberation_votes WHERE id=?",
                (rs, rowNum) -> new DeliberationResponses.Item(rs.getLong(1), null, null,
                        rs.getLong(2), rs.getString(3), rs.getTimestamp(4).toInstant()), voteId);
    }

    private void requireTopicBelongsToDeliberation(Long groupId, Long deliberationId, Long topicId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM deliberations d JOIN deliberation_sessions s ON s.deliberation_id=d.id "
                        + "JOIN deliberation_topics t ON t.session_id=s.id "
                        + "WHERE d.id=? AND d.group_id=? AND t.id=?",
                Integer.class, deliberationId, groupId, topicId);
        if (count == null || count == 0) {
            throw notFound("话题不存在");
        }
    }

    @Transactional
    public DeliberationResponses.Item addTopic(Long userId, Long groupId, Long deliberationId, String name) {
        return addTopic(userId, groupId, deliberationId, name, null);
    }

    @Transactional
    public DeliberationResponses.Item addTopic(Long userId, Long groupId, Long deliberationId, String name, String topicType) {
        auth.me(userId);
        requireMember(userId, groupId);
        requireActiveGroup(groupId);
        Long sessionId = jdbc.queryForObject(
                "SELECT s.id FROM deliberation_sessions s JOIN deliberations d ON d.id=s.deliberation_id "
                        + "WHERE d.id=? AND d.group_id=? ORDER BY s.id DESC LIMIT 1",
                Long.class, deliberationId, groupId);
        Long topicId = jdbc.queryForObject(
                "INSERT INTO deliberation_topics(session_id,topic_type,name,created_by) VALUES (?,?,?,?) RETURNING id",
                Long.class, sessionId, normalizeTopicType(topicType), name.trim(), userId);
        audit(deliberationId, userId, "TOPIC", topicId, "CREATED");
        return new DeliberationResponses.Item(topicId, null, name.trim(), userId, null, java.time.Instant.now());
    }

    @Transactional
    public DeliberationResponses.Status confirmVersion(Long userId, Long groupId, Long deliberationId, Long topicId, Long versionId) {
        auth.me(userId);
        requireOwner(userId, groupId);
        requireActiveGroup(groupId);
        requireTopicAndVersionBelongToDeliberation(groupId, deliberationId, topicId, versionId);
        Integer latest = jdbc.queryForObject("SELECT MAX(version_no) FROM deliberation_topic_versions WHERE topic_id=?", Integer.class, topicId);
        Integer selected = jdbc.queryForObject("SELECT version_no FROM deliberation_topic_versions WHERE id=?", Integer.class, versionId);
        if (latest == null || !latest.equals(selected)) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_NOT_LATEST", "只能确认最新版本");
        }
        jdbc.update("UPDATE deliberation_topic_versions SET is_confirmed=TRUE,confirmed_by=?,confirmed_at=CURRENT_TIMESTAMP WHERE id=?", userId, versionId);
        jdbc.update("UPDATE deliberation_topics SET status='RESOLVED' WHERE id=?", topicId);
        return jdbc.queryForObject("SELECT id,status,created_at FROM deliberation_topics WHERE id=?",
                (rs, rowNum) -> new DeliberationResponses.Status(rs.getLong(1), rs.getString(2), rs.getTimestamp(3).toInstant()), topicId);
    }

    @Transactional
    public DeliberationResponses.Status sessionState(Long userId, Long groupId, Long deliberationId, String status) {
        auth.me(userId);
        requireOwner(userId, groupId);
        requireActiveGroup(groupId);
        Integer deliberationExists = jdbc.queryForObject("SELECT count(*) FROM deliberations WHERE id=? AND group_id=?",
                Integer.class, deliberationId, groupId);
        if (deliberationExists == null || deliberationExists == 0) throw notFound("协商不存在");
        String normalized = normalize(status);
        if (!Set.of("ACTIVE", "CLOSED").contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "会话状态无效");
        }
        int updated = jdbc.update("UPDATE deliberation_sessions SET status=?, ended_at=CASE WHEN ?='CLOSED' THEN CURRENT_TIMESTAMP ELSE ended_at END "
                        + "WHERE id=(SELECT id FROM deliberation_sessions WHERE deliberation_id=? ORDER BY id DESC LIMIT 1)",
                normalized, normalized, deliberationId);
        if (updated != 1) throw notFound("会话不存在");
        audit(deliberationId, userId, "SESSION", deliberationId, "STATE_CHANGED");
        return jdbc.queryForObject("SELECT id,status,COALESCE(ended_at,started_at) FROM deliberation_sessions WHERE deliberation_id=? ORDER BY id DESC LIMIT 1",
                (rs, rowNum) -> new DeliberationResponses.Status(rs.getLong(1), rs.getString(2), rs.getTimestamp(3).toInstant()), deliberationId);
    }

    @Transactional
    public DeliberationResponses.Status topicState(Long userId, Long groupId, Long deliberationId, Long topicId, String status) {
        auth.me(userId);
        requireOwner(userId, groupId);
        requireActiveGroup(groupId);
        requireTopicBelongsToDeliberation(groupId, deliberationId, topicId);
        String normalized = normalize(status);
        if (!Set.of("OPEN", "RESOLVED", "SKIPPED").contains(normalized)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "话题状态无效");
        }
        int updated = jdbc.update("UPDATE deliberation_topics SET status=? WHERE id=?", normalized, topicId);
        if (updated != 1) throw notFound("话题不存在");
        audit(deliberationId, userId, "TOPIC", topicId, "STATE_CHANGED");
        return jdbc.queryForObject("SELECT id,status,created_at FROM deliberation_topics WHERE id=?",
                (rs, rowNum) -> new DeliberationResponses.Status(rs.getLong(1), rs.getString(2), rs.getTimestamp(3).toInstant()), topicId);
    }

    private void requireTopicAndVersionBelongToDeliberation(Long groupId, Long deliberationId,
            Long topicId, Long versionId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM deliberations d JOIN deliberation_sessions s ON s.deliberation_id=d.id "
                        + "JOIN deliberation_topics t ON t.session_id=s.id "
                        + "JOIN deliberation_topic_versions v ON v.topic_id=t.id "
                        + "WHERE d.id=? AND d.group_id=? AND t.id=? AND v.id=?",
                Integer.class, deliberationId, groupId, topicId, versionId);
        if (count == null || count == 0) {
            throw notFound("版本不存在");
        }
    }

    private void requireOwner(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND role='OWNER' AND left_at IS NULL",
                Integer.class, groupId, userId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "只有群主可以修改协商状态");
        }
    }

    private void requireMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL",
                Integer.class, groupId, userId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员");
        }
    }

    private void requireReadableMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw notFound("协商不存在");
    }

    private void requireActiveGroup(Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM travel_groups WHERE id=? AND status='ACTIVE'",
                Integer.class, groupId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "GROUP_NOT_FOUND", "活动不存在或已解散");
        }
    }

    private void audit(Long deliberationId, Long actorId, String entityType, Long entityId, String action) {
        jdbc.update("INSERT INTO deliberation_audits(deliberation_id,actor_id,entity_type,entity_id,action) VALUES (?,?,?,?,?)",
                deliberationId, actorId, entityType, entityId, action);
    }

    private boolean isAllowedTransition(String current, String target) {
        return ("DRAFT".equals(current) && "OPEN".equals(target))
                || ("OPEN".equals(current) && "CONCLUDED".equals(target))
                || ("CONCLUDED".equals(current) && "ARCHIVED".equals(target));
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeTopicType(String value) {
        String normalized = normalize(value);
        return Set.of("GENERAL", "PLACE", "DINING", "ACTIVITY").contains(normalized) ? normalized : "GENERAL";
    }

    private ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }
}
