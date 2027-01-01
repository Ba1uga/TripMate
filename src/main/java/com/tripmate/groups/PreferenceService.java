package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PreferenceService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final ObjectMapper mapper;

    public PreferenceService(JdbcTemplate jdbc, AuthService auth, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.mapper = mapper;
    }

    public PreferenceResponses.Detail get(Long userId, Long groupId) {
        auth.me(userId);
        requireReadableMember(userId, groupId);
        return find(userId, groupId).orElseGet(() -> empty(userId, groupId));
    }

    public PreferenceResponses.ActivitySummary getActivitySummary(Long userId, Long groupId) {
        auth.me(userId);
        requireReadableMember(userId, groupId);
        requireActiveGroup(groupId);
        SummaryStats stats = jdbc.query("""
                SELECT ?,
                       count(m.user_id)::int,
                       count(p.user_id)::int,
                       coalesce(bool_or(p.indoor_outdoor = 'INDOOR'), false)
                         AND coalesce(bool_or(p.indoor_outdoor = 'OUTDOOR'), false),
                       coalesce(bool_or(p.consumption_preference = 'ECONOMY'), false)
                         AND coalesce(bool_or(p.consumption_preference = 'PREMIUM'), false),
                       count(*) FILTER (WHERE p.user_id IS NOT NULL AND (p.budget_max IS NOT NULL OR p.max_distance_km IS NOT NULL
                         OR p.cannot_eat <> '[]'::jsonb OR p.disliked_foods <> '[]'::jsonb
                         OR p.dietary_scene <> 'NONE'))::int
                FROM group_members m
                LEFT JOIN member_preferences p ON p.group_id = m.group_id AND p.user_id = m.user_id
                WHERE m.group_id = ? AND m.left_at IS NULL
                """, (rs, rowNum) -> new SummaryStats(rs.getLong(1), rs.getInt(2), rs.getInt(3),
                rs.getBoolean(4), rs.getBoolean(5), rs.getInt(6)), groupId, groupId).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Preference summary query returned no row"));
        List<String> conflicts = new java.util.ArrayList<>();
        if (stats.indoorOutdoorConflict()) conflicts.add("INDOOR_OUTDOOR");
        if (stats.consumptionConflict()) conflicts.add("CONSUMPTION");
        return new PreferenceResponses.ActivitySummary(stats.groupId(), stats.memberCount(), stats.submittedCount(),
                stats.sensitiveConstraintMemberCount(), List.copyOf(conflicts), findMemberDetails(groupId));
    }

    private List<PreferenceResponses.MemberDetail> findMemberDetails(Long groupId) {
        return jdbc.query("""
                SELECT m.user_id, u.nickname, p.interests, p.indoor_outdoor, p.atmosphere_preferences,
                       p.preferred_time_slots, p.disliked_activities, p.available_time_slots, p.cuisine_preferences
                FROM group_members m
                JOIN users u ON u.id = m.user_id
                LEFT JOIN member_preferences p ON p.group_id = m.group_id AND p.user_id = m.user_id
                WHERE m.group_id = ? AND m.left_at IS NULL
                ORDER BY m.joined_at, m.user_id
                """, (rs, rowNum) -> new PreferenceResponses.MemberDetail(
                rs.getLong("user_id"), rs.getString("nickname"),
                parseArray(rs.getString("interests")), defaultValue(rs.getString("indoor_outdoor"), "ANY"),
                parseArray(rs.getString("atmosphere_preferences")), parseStrings(rs.getString("preferred_time_slots")),
                parseArray(rs.getString("disliked_activities")), parseStrings(rs.getString("available_time_slots")),
                parseStrings(rs.getString("cuisine_preferences"))), groupId);
    }

    @Transactional
    public PreferenceResponses.Detail put(Long userId, Long groupId, PreferenceRequests.Update request) {
        auth.me(userId);
        requireMembership(userId, groupId);
        requireActiveGroup(groupId);
        String indoor = value(request.indoorOutdoor(), "ANY");
        String consumption = value(request.consumptionPreference(), "MODERATE");
        String dietary = value(request.dietaryScene(), "NONE");
        jdbc.update("""
                INSERT INTO member_preferences
                  (group_id,user_id,budget_max,interests,indoor_outdoor,consumption_preference,
                   atmosphere_preferences,max_distance_km,preferred_time_slots,disliked_activities,
                   available_time_slots,cuisine_preferences,cannot_eat,disliked_foods,dietary_scene,preference_weights)
                VALUES (?,?,?,?::jsonb,?,?,?::jsonb,?,?::jsonb,?::jsonb,?::jsonb,?::jsonb,?::jsonb,?::jsonb,?,?::jsonb)
                ON CONFLICT (group_id,user_id) DO UPDATE SET budget_max=EXCLUDED.budget_max,
                  interests=EXCLUDED.interests, indoor_outdoor=EXCLUDED.indoor_outdoor,
                  consumption_preference=EXCLUDED.consumption_preference,
                  atmosphere_preferences=EXCLUDED.atmosphere_preferences,max_distance_km=EXCLUDED.max_distance_km,
                  preferred_time_slots=EXCLUDED.preferred_time_slots,disliked_activities=EXCLUDED.disliked_activities,
                  available_time_slots=EXCLUDED.available_time_slots,cuisine_preferences=EXCLUDED.cuisine_preferences,
                  cannot_eat=EXCLUDED.cannot_eat,disliked_foods=EXCLUDED.disliked_foods,
                  dietary_scene=EXCLUDED.dietary_scene,preference_weights=EXCLUDED.preference_weights,
                  updated_at=CURRENT_TIMESTAMP
                """, groupId, userId, request.budgetMax(), json(request.interests()), indoor, consumption,
                json(request.atmospherePreferences()), request.maxDistanceKm(), json(request.preferredTimeSlots()),
                json(request.dislikedActivities()), json(request.availableTimeSlots()), json(request.cuisinePreferences()),
                json(request.cannotEat()), json(request.dislikedFoods()), dietary,
                json(request.preferenceWeights() == null ? mapper.createObjectNode() : request.preferenceWeights()));
        return find(userId, groupId).orElseThrow();
    }

    private java.util.Optional<PreferenceResponses.Detail> find(Long userId, Long groupId) {
        return jdbc.query("SELECT group_id,user_id,budget_max,interests,indoor_outdoor,consumption_preference,"
                + "atmosphere_preferences,max_distance_km,preferred_time_slots,disliked_activities,available_time_slots,"
                + "cuisine_preferences,cannot_eat,disliked_foods,dietary_scene,preference_weights "
                + "FROM member_preferences WHERE group_id=? AND user_id=?", this::map, groupId, userId).stream().findFirst();
    }

    private PreferenceResponses.Detail map(ResultSet rs, int rowNum) throws SQLException {
        return new PreferenceResponses.Detail(rs.getLong("group_id"), rs.getLong("user_id"), rs.getBigDecimal("budget_max"),
                parseArray(rs.getString("interests")), rs.getString("indoor_outdoor"), rs.getString("consumption_preference"),
                parseArray(rs.getString("atmosphere_preferences")), rs.getBigDecimal("max_distance_km"),
                parseStrings(rs.getString("preferred_time_slots")), parseArray(rs.getString("disliked_activities")),
                parseStrings(rs.getString("available_time_slots")), parseStrings(rs.getString("cuisine_preferences")),
                parseStrings(rs.getString("cannot_eat")), parseStrings(rs.getString("disliked_foods")),
                rs.getString("dietary_scene"), parseNode(rs.getString("preference_weights")));
    }

    private PreferenceResponses.Detail empty(Long userId, Long groupId) {
        return new PreferenceResponses.Detail(groupId, userId, null, List.of(), "ANY", "MODERATE", List.of(), null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), "NONE", mapper.createObjectNode());
    }

    private List<JsonNode> parseArray(String value) {
        if (value == null || value.isBlank()) return List.of();
        JsonNode node = parseNode(value);
        return node != null && node.isArray() ? java.util.stream.StreamSupport.stream(node.spliterator(), false).toList() : List.of();
    }

    private List<String> parseStrings(String value) { return parseArray(value).stream().filter(JsonNode::isTextual).map(JsonNode::textValue).toList(); }
    private JsonNode parseNode(String value) { try { return mapper.readTree(value); } catch (RuntimeException ex) { throw new IllegalStateException("Invalid JSON in preferences", ex); } }
    private String json(Object value) { try { return mapper.writeValueAsString(value == null ? List.of() : value); } catch (RuntimeException ex) { throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "JSON 字段格式错误"); } }
    private String value(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }
    private String defaultValue(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }

    record SummaryStats(Long groupId, int memberCount, int submittedCount, boolean indoorOutdoorConflict,
                        boolean consumptionConflict, int sensitiveConstraintMemberCount) {}

    private void requireActiveGroup(Long groupId) {
        String status = jdbc.query("SELECT status FROM travel_groups WHERE id=?", (r, n) -> r.getString(1), groupId).stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在"));
        if (!"ACTIVE".equals(status)) throw new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动为只读");
    }

    private void requireMembership(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员");
    }

    private void requireReadableMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在");
    }
}
