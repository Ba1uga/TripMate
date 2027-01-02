package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DemandService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final ObjectMapper mapper;

    public DemandService(JdbcTemplate jdbc, AuthService auth, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.mapper = mapper;
    }

    public DemandResponses.Detail get(Long userId, Long groupId) {
        auth.me(userId);
        requireReadableMember(userId, groupId);
        return find(groupId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组需求不存在"));
    }

    @Transactional
    public DemandResponses.Detail put(Long userId, Long groupId, DemandRequests.Update request) {
        auth.me(userId);
        requireMembership(userId, groupId);
        requireOwner(userId, groupId);
        requireActiveGroup(groupId);
        validateMembers(groupId, request.participantIds());
        String slots = json(request.availableTimeSlots());
        String areas = json(request.activityAreas() == null ? List.of() : request.activityAreas());
        DemandResponses.Detail existing = find(groupId).orElse(null);
        if (existing != null && request.version() != null && !Objects.equals(request.version(), existing.version())) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "群组需求版本已更新");
        }
        if (existing == null) {
            jdbc.update("""
                    INSERT INTO group_demands
                      (group_id, origin_name, origin_longitude, origin_latitude, version,
                       available_time_slots, traveler_count, activity_areas, travel_mode,
                       planned_duration_min, budget_min, budget_max)
                    VALUES (?, ?, ?, ?, 1, ?::jsonb, ?, ?::jsonb, ?, ?, ?, ?)
                    """, groupId, request.origin().name().trim(), request.origin().longitude(),
                    request.origin().latitude(), slots, participantCount(groupId, request.participantIds()),
                    areas, request.travelMode(), request.plannedDurationMin(), request.budgetMin(), request.budgetMax());
        } else {
            long nextVersion = existing.version() + 1;
            int changed = jdbc.update("""
                    UPDATE group_demands SET origin_name=?, origin_longitude=?, origin_latitude=?, version=?,
                      available_time_slots=?::jsonb, traveler_count=?, activity_areas=?::jsonb, travel_mode=?,
                      planned_duration_min=?, budget_min=?, budget_max=?, updated_at=CURRENT_TIMESTAMP
                    WHERE group_id=? AND version=?
                    """, request.origin().name().trim(), request.origin().longitude(), request.origin().latitude(),
                    nextVersion, slots, participantCount(groupId, request.participantIds()), areas,
                    request.travelMode(), request.plannedDurationMin(), request.budgetMin(), request.budgetMax(),
                    groupId, existing.version());
            if (changed != 1) {
                throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "群组需求版本已更新");
            }
        }
        jdbc.update("DELETE FROM group_demand_participants WHERE group_id=?", groupId);
        List<Long> participants = request.participantIds() == null || request.participantIds().isEmpty()
                ? jdbc.queryForList("SELECT user_id FROM group_members WHERE group_id=? AND left_at IS NULL ORDER BY user_id",
                        Long.class, groupId)
                : request.participantIds();
        for (Long participantId : participants) {
            jdbc.update("INSERT INTO group_demand_participants (group_id, user_id) VALUES (?, ?)", groupId, participantId);
        }
        return find(groupId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组需求不存在"));
    }

    private java.util.Optional<DemandResponses.Detail> find(Long groupId) {
        return jdbc.query("""
                SELECT group_id, version, origin_name, origin_longitude, origin_latitude,
                       available_time_slots, activity_areas, travel_mode, planned_duration_min,
                       budget_min, budget_max
                FROM group_demands WHERE group_id=?
                """, this::map, groupId).stream().findFirst();
    }

    private DemandResponses.Detail map(ResultSet rs, int rowNum) throws SQLException {
        List<Long> participants = jdbc.queryForList(
                "SELECT user_id FROM group_demand_participants WHERE group_id=? ORDER BY user_id",
                Long.class, rs.getLong("group_id"));
        return new DemandResponses.Detail(rs.getLong("group_id"), rs.getLong("version"),
                new DemandRequests.Origin(rs.getString("origin_name"), rs.getBigDecimal("origin_longitude"),
                        rs.getBigDecimal("origin_latitude")), parseArray(rs.getString("available_time_slots")),
                parseStrings(rs.getString("activity_areas")), rs.getString("travel_mode"),
                rs.getInt("planned_duration_min"), rs.getBigDecimal("budget_min"),
                rs.getBigDecimal("budget_max"), participants);
    }

    private List<JsonNode> parseArray(String value) {
        try {
            JsonNode node = mapper.readTree(value);
            return node == null || !node.isArray() ? List.of() : java.util.stream.StreamSupport.stream(node.spliterator(), false).toList();
        } catch (RuntimeException ex) { throw new IllegalStateException("Invalid JSON in group demand", ex); }
    }

    private List<String> parseStrings(String value) {
        return parseArray(value).stream().filter(JsonNode::isTextual).map(JsonNode::textValue).toList();
    }

    private String json(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (RuntimeException ex) { throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "JSON 字段格式错误"); }
    }

    private int participantCount(Long groupId, List<Long> ids) {
        return ids == null || ids.isEmpty()
                ? jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND left_at IS NULL", Integer.class, groupId)
                : ids.size();
    }

    private void validateMembers(Long groupId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        // Validate each id with a simple query for portability across JDBC drivers.
        for (Long id : ids) {
            Integer member = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, id);
            if (member == null || member == 0) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PARTICIPANT", "参与成员必须是当前群成员");
        }
    }

    private void requireMembership(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员");
    }

    private void requireReadableMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在");
    }

    private void requireOwner(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND role='OWNER' AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.FORBIDDEN, "OWNER_ONLY", "仅群主可修改群组需求");
    }

    private void requireActiveGroup(Long groupId) {
        String status = jdbc.query("SELECT status FROM travel_groups WHERE id=?", (rs, rowNum) -> rs.getString("status"), groupId)
                .stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在"));
        if (!"ACTIVE".equals(status)) {
            throw new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动为只读");
        }
    }
}
