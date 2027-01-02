package com.tripmate.groups;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;

    public GroupService(JdbcTemplate jdbc, AuthService auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }

    @Transactional
    public GroupResponses.Summary create(Long userId, GroupRequests.Create request) {
        auth.me(userId);
        String name = request.name().trim();
        String targetCity = request.targetCity() == null ? null : request.targetCity().trim();
        Long groupId = jdbc.queryForObject(
                "INSERT INTO travel_groups (name, target_city, travel_date) VALUES (?, ?, ?) RETURNING id",
                Long.class, name, targetCity, request.travelDate());
        jdbc.update("INSERT INTO group_members (group_id, user_id, role) VALUES (?, ?, 'OWNER')",
                groupId, userId);
        return summary(userId, groupId);
    }

    public List<GroupResponses.Summary> list(Long userId) {
        auth.me(userId);
        return jdbc.query("""
                SELECT g.id, g.name, g.target_city, g.travel_date, g.status, gm.role,
                       (SELECT count(*) FROM group_members all_gm
                        WHERE all_gm.group_id = g.id AND all_gm.left_at IS NULL) AS member_count
                FROM travel_groups g
                JOIN group_members gm ON gm.group_id = g.id
                WHERE gm.user_id = ? AND gm.left_at IS NULL
                ORDER BY g.updated_at DESC, g.id DESC
                """, (rs, rowNum) -> new GroupResponses.Summary(
                rs.getLong("id"), rs.getString("name"), rs.getString("target_city"),
                rs.getObject("travel_date", LocalDate.class), rs.getString("status"),
                rs.getString("role"), rs.getInt("member_count")), userId);
    }

    public List<GroupResponses.ParticipatingSummary> listParticipating(Long userId) {
        auth.me(userId);
        return jdbc.query("""
                SELECT g.id, g.name, g.target_city, g.travel_date, g.status,
                       (SELECT count(*) FROM group_members all_gm
                        WHERE all_gm.group_id = g.id AND all_gm.left_at IS NULL) AS member_count,
                       COALESCE(NULLIF(owner_user.nickname, ''), owner_user.username) AS owner_name
                FROM travel_groups g
                JOIN group_members gm ON gm.group_id = g.id AND gm.user_id = ?
                JOIN group_members owner_member ON owner_member.group_id = g.id
                     AND owner_member.role = 'OWNER' AND owner_member.left_at IS NULL
                JOIN users owner_user ON owner_user.id = owner_member.user_id
                 WHERE gm.role = 'MEMBER' AND gm.left_at IS NULL AND g.status IN ('ACTIVE','DISSOLVED')
                ORDER BY g.updated_at DESC, g.id DESC
                """, (rs, rowNum) -> new GroupResponses.ParticipatingSummary(
                rs.getLong("id"), rs.getString("name"), rs.getString("target_city"),
                rs.getObject("travel_date", LocalDate.class), rs.getString("status"),
                rs.getInt("member_count"), rs.getString("owner_name")), userId);
    }

    public GroupResponses.Detail detail(Long userId, Long groupId) {
        auth.me(userId);
        requireReadableMember(userId, groupId);
        GroupRow group = jdbc.query("""
                SELECT id, name, target_city, travel_date, status, created_at, updated_at
                FROM travel_groups WHERE id = ?
                """, this::mapGroup, groupId).stream().findFirst().orElseThrow(this::notFound);
        List<GroupResponses.Member> members = jdbc.query("""
                SELECT u.id AS user_id, u.username, u.nickname, u.avatar_url,
                       gm.role, gm.joined_at
                FROM group_members gm
                JOIN users u ON u.id = gm.user_id
                WHERE gm.group_id = ? AND gm.left_at IS NULL
                ORDER BY CASE WHEN gm.role = 'OWNER' THEN 0 ELSE 1 END, gm.joined_at, u.id
                """, (rs, rowNum) -> new GroupResponses.Member(
                rs.getLong("user_id"), rs.getString("username"), rs.getString("nickname"),
                rs.getString("avatar_url"), rs.getString("role"), instant(rs.getTimestamp("joined_at"))), groupId);
        return new GroupResponses.Detail(group.id(), group.name(), group.targetCity(), group.travelDate(),
                group.status(), instant(group.createdAt()), instant(group.updatedAt()), members);
    }

    @Transactional
    public GroupResponses.Summary updatePlan(Long userId, Long groupId, GroupRequests.UpdatePlan request) {
        auth.me(userId);
        requireReadableMember(userId, groupId);
        requireOwner(userId, groupId);
        String status = jdbc.queryForObject("SELECT status FROM travel_groups WHERE id = ?", String.class, groupId);
        if ("DISSOLVED".equals(status)) {
            throw new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动不能修改计划");
        }
        if (request.targetCity() == null && request.travelDate() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_UPDATE", "至少提供一个计划字段");
        }
        String city = request.targetCity() == null ? null : request.targetCity().trim();
        if (request.targetCity() != null) {
            jdbc.update("UPDATE travel_groups SET target_city = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", city, groupId);
        }
        if (request.travelDate() != null) {
            jdbc.update("UPDATE travel_groups SET travel_date = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", request.travelDate(), groupId);
        }
        return summary(userId, groupId);
    }

    private void requireOwner(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id = ? AND user_id = ? AND role = 'OWNER' AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OWNER_ONLY", "仅群主可修改活动计划");
        }
    }

    private GroupResponses.Summary summary(Long userId, Long groupId) {
        return jdbc.query("""
                SELECT g.id, g.name, g.target_city, g.travel_date, g.status, gm.role,
                       (SELECT count(*) FROM group_members all_gm
                        WHERE all_gm.group_id = g.id AND all_gm.left_at IS NULL) AS member_count
                FROM travel_groups g JOIN group_members gm ON gm.group_id = g.id
                WHERE g.id = ? AND gm.user_id = ? AND gm.left_at IS NULL
                """, (rs, rowNum) -> new GroupResponses.Summary(
                rs.getLong("id"), rs.getString("name"), rs.getString("target_city"),
                rs.getObject("travel_date", LocalDate.class), rs.getString("status"),
                rs.getString("role"), rs.getInt("member_count")), groupId, userId)
                .stream().findFirst().orElseThrow(this::notFound);
    }

    private void requireMembership(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM group_members WHERE group_id = ? AND user_id = ? AND left_at IS NULL",
                Integer.class, groupId, userId);
        if (count == null || count == 0) {
            if (jdbc.queryForObject("SELECT count(*) FROM travel_groups WHERE id = ?", Integer.class, groupId) == 0) {
                throw notFound();
            }
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员");
        }
    }

    private void requireReadableMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject(
                "SELECT count(*) FROM group_members WHERE group_id = ? AND user_id = ? AND left_at IS NULL",
                Integer.class, groupId, userId);
        if (count == null || count == 0) throw notFound();
    }


    private GroupRow mapGroup(ResultSet rs, int rowNum) throws SQLException {
        return new GroupRow(rs.getLong("id"), rs.getString("name"), rs.getString("target_city"),
                rs.getObject("travel_date", LocalDate.class), rs.getString("status"),
                rs.getTimestamp("created_at"), rs.getTimestamp("updated_at"));
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在");
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private record GroupRow(Long id, String name, String targetCity, LocalDate travelDate,
                            String status, Timestamp createdAt, Timestamp updatedAt) {
    }
}
