package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DayPlanService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final ObjectMapper mapper;

    public DayPlanService(JdbcTemplate jdbc, AuthService auth, ObjectMapper mapper) {
        this.jdbc = jdbc; this.auth = auth; this.mapper = mapper;
    }

    @Transactional
    public DayPlanResponses.Detail generate(Long userId, Long groupId) {
        auth.me(userId); requireMember(userId, groupId); requireActiveGroup(groupId);
        List<TopicVersion> versions = jdbc.query("""
                SELECT t.topic_type, v.content::text FROM deliberations d
                JOIN deliberation_sessions s ON s.deliberation_id=d.id
                JOIN deliberation_topics t ON t.session_id=s.id
                JOIN deliberation_topic_versions v ON v.topic_id=t.id
                WHERE d.group_id=? AND v.is_confirmed=true
                  AND v.version_no=(SELECT MAX(v2.version_no) FROM deliberation_topic_versions v2 WHERE v2.topic_id=t.id)
                  AND t.topic_type IN ('PLACE','DINING','ACTIVITY')
                """, (rs, n) -> new TopicVersion(rs.getString(1), mapper.readTree(rs.getString(2))), groupId);
        if (versions.stream().map(TopicVersion::type).distinct().count() != 3) {
            throw new ApiException(HttpStatus.CONFLICT, "TOPICS_NOT_CONFIRMED", "地点、餐饮、活动话题均确认后才能生成当天计划");
        }
        JsonNode overview = mapper.createArrayNode().addAll(versions.stream().map(TopicVersion::content).toList());
        JsonNode conflicts = mapper.createArrayNode();
        jdbc.update("INSERT INTO day_plans(group_id,status,overview,conflicts,created_by) VALUES (?, 'DRAFT', ?::jsonb, ?::jsonb, ?)",
                groupId, overview.toString(), conflicts.toString(), userId);
        Long id = jdbc.queryForObject("SELECT currval(pg_get_serial_sequence('day_plans','id'))", Long.class);
        return get(userId, groupId, id);
    }

    public DayPlanResponses.Detail get(Long userId, Long groupId, Long id) {
        auth.me(userId); requireReadableMember(userId, groupId);
        try {
            return jdbc.queryForObject("""
                    SELECT p.id,p.group_id,p.status,p.overview::text,p.conflicts::text,
                    (SELECT count(*) FROM day_plan_votes v WHERE v.day_plan_id=p.id AND v.choice='FOR'),
                    (SELECT count(*) FROM day_plan_votes v WHERE v.day_plan_id=p.id AND v.choice='AGAINST'),p.created_at,p.confirmed_at
                    FROM day_plans p WHERE p.id=? AND p.group_id=?
                    """, (rs, n) -> new DayPlanResponses.Detail(rs.getLong(1), rs.getLong(2), rs.getString(3),
                            mapper.readTree(rs.getString(4)), mapper.readTree(rs.getString(5)), rs.getLong(6), rs.getLong(7),
                            rs.getTimestamp(8).toInstant(), rs.getTimestamp(9) == null ? null : rs.getTimestamp(9).toInstant()), id, groupId);
        } catch (EmptyResultDataAccessException ex) { throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "当天计划不存在"); }
    }

    public DayPlanResponses.Detail latest(Long userId, Long groupId) {
        auth.me(userId); requireReadableMember(userId, groupId);
        Long id = jdbc.query("SELECT id FROM day_plans WHERE group_id=? ORDER BY created_at DESC,id DESC LIMIT 1",
                (rs, rowNum) -> rs.getLong(1), groupId).stream().findFirst().orElse(null);
        return id == null ? null : get(userId, groupId, id);
    }

    @Transactional
    public DayPlanResponses.Detail vote(Long userId, Long groupId, Long id, DayPlanRequests.Vote request) {
        auth.me(userId); requireMember(userId, groupId); requireActiveGroup(groupId);
        String choice = request.choice() == null ? "" : request.choice().trim().toUpperCase();
        if (!List.of("FOR", "AGAINST").contains(choice)) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CHOICE", "当天计划投票仅支持 FOR 或 AGAINST");
        get(userId, groupId, id);
        jdbc.update("INSERT INTO day_plan_votes(day_plan_id,voter_id,choice) VALUES (?,?,?) ON CONFLICT(day_plan_id,voter_id) DO UPDATE SET choice=EXCLUDED.choice", id, userId, choice);
        Integer members = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND left_at IS NULL", Integer.class, groupId);
        Integer approvals = jdbc.queryForObject("SELECT count(*) FROM day_plan_votes WHERE day_plan_id=? AND choice='FOR'", Integer.class, id);
        if (members != null && approvals != null && approvals.equals(members)) jdbc.update("UPDATE day_plans SET status='CONFIRMED',confirmed_at=CURRENT_TIMESTAMP WHERE id=?", id);
        return get(userId, groupId, id);
    }

    private void requireActiveGroup(Long groupId) {
        String status = jdbc.query("SELECT status FROM travel_groups WHERE id=?", (r, n) -> r.getString(1), groupId).stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在"));
        if (!"ACTIVE".equals(status)) throw new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动为只读");
    }

    private void requireMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员");
    }
    private void requireReadableMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在");
    }
    private record TopicVersion(String type, JsonNode content) {}
}
