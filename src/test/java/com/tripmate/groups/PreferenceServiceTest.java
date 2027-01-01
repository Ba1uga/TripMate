package com.tripmate.groups;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.tripmate.auth.AuthService;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.tripmate.common.ApiException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class PreferenceServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private AuthService auth;

    @Test
    void missingPreferenceReturnsPrivateEmptyViewForCurrentMember() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(11L), eq(7L))).thenReturn(List.of());

        PreferenceResponses.Detail detail = new PreferenceService(jdbc, auth, new ObjectMapper()).get(7L, 11L);

        assertEquals(7L, detail.userId());
        assertEquals(11L, detail.groupId());
        assertEquals("ANY", detail.indoorOutdoor());
        assertEquals(List.of(), detail.cannotEat());
    }

    @Test
    void activitySummaryRequiresActiveMemberAndReturnsSafeMemberDetailsAndAggregates() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(1);
        when(jdbc.query(eq("SELECT status FROM travel_groups WHERE id=?"), any(RowMapper.class), eq(11L)))
                .thenReturn(List.of("ACTIVE"));
        when(jdbc.query(contains("count(*) FILTER"), any(RowMapper.class), eq(11L), eq(11L)))
                .thenReturn(List.of(new PreferenceService.SummaryStats(11L, 3, 2, true, false, 1)));
        when(jdbc.query(contains("JOIN users u ON u.id = m.user_id"), any(RowMapper.class), eq(11L))).thenReturn(List.of());

        PreferenceResponses.ActivitySummary summary = new PreferenceService(jdbc, auth, new ObjectMapper())
                .getActivitySummary(7L, 11L);

        assertEquals(3, summary.memberCount());
        assertEquals(2, summary.submittedCount());
        assertEquals(1, summary.sensitiveConstraintMemberCount());
        assertEquals(List.of("INDOOR_OUTDOOR"), summary.conflictCategories());
        org.mockito.Mockito.verify(jdbc).query(argThat(sql -> sql.contains("u.nickname")
                        && sql.contains("p.preferred_time_slots") && sql.contains("p.cuisine_preferences")
                        && !sql.contains("budget_max") && !sql.contains("max_distance_km")
                        && !sql.contains("cannot_eat") && !sql.contains("disliked_foods")
                        && !sql.contains("consumption_preference")), any(RowMapper.class), eq(11L));
    }

    @Test
    void activitySummaryRejectsDissolvedGroup() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(1);
        when(jdbc.query(eq("SELECT status FROM travel_groups WHERE id=?"), any(RowMapper.class), eq(11L)))
                .thenReturn(List.of("DISSOLVED"));

        ApiException error = assertThrows(ApiException.class, () -> new PreferenceService(jdbc, auth, new ObjectMapper())
                .getActivitySummary(7L, 11L));
        assertEquals("GROUP_DISSOLVED", error.code());
    }

    @Test
    void activitySummaryRejectsNonMemberWithoutReadingDetails() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(0);

        ApiException error = assertThrows(ApiException.class, () -> new PreferenceService(jdbc, auth, new ObjectMapper())
                .getActivitySummary(7L, 11L));

        assertEquals("NOT_FOUND", error.code());
        org.mockito.Mockito.verify(jdbc, org.mockito.Mockito.never())
                .queryForObject(argThat(sql -> sql.contains("FROM group_members m")), any(RowMapper.class), eq(11L), eq(11L));
    }
}
