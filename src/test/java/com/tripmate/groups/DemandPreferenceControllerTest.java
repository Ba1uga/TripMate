package com.tripmate.groups;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiException;
import com.tripmate.common.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class DemandPreferenceControllerTest {
    @Mock private DemandService demands;
    @Mock private PreferenceService preferences;
    @Mock private AuthSessionService sessions;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DemandPreferenceController(demands, preferences, sessions))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void memberCanReadAggregatedDemand() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(demands.get(7L, 11L)).thenReturn(new DemandResponses.Detail(11L, 2L,
                new DemandRequests.Origin("五四广场", new BigDecimal("120.38"), new BigDecimal("36.06")),
                List.of(), List.of("市南区"), "SUBWAY", 180, new BigDecimal("50"), new BigDecimal("200"), List.of(7L, 8L)));

        mvc.perform(get("/api/v1/groups/11/demand").header("Authorization", "Bearer token"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.groupId").value(11)).andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.participantIds[1]").value(8));
    }

    @Test
    void ownerCanWriteDemand() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(demands.put(eq(7L), eq(11L), any(DemandRequests.Update.class))).thenReturn(
                new DemandResponses.Detail(11L, 1L,
                        new DemandRequests.Origin("起点", new BigDecimal("120"), new BigDecimal("36")),
                        List.of(), List.of(), "WALKING", 60, null, new BigDecimal("100"), List.of(7L)));

        mvc.perform(put("/api/v1/groups/11/demand").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"origin\":{\"name\":\"起点\",\"longitude\":120,\"latitude\":36},"
                                + "\"availableTimeSlots\":[{\"start\":\"09:00\",\"end\":\"12:00\"}],"
                                + "\"travelMode\":\"WALKING\",\"plannedDurationMin\":60,\"budgetMax\":100}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.travelMode").value("WALKING"));
    }

    @Test
    void rejectsDemandWriteForNonOwnerWithOwnerOnlyCode() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(9L);
        when(demands.put(eq(9L), eq(11L), any(DemandRequests.Update.class)))
                .thenThrow(new ApiException(HttpStatus.FORBIDDEN, "OWNER_ONLY", "仅群主可修改群组需求"));

        mvc.perform(put("/api/v1/groups/11/demand").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"origin\":{\"name\":\"起点\",\"longitude\":120,\"latitude\":36},"
                                + "\"availableTimeSlots\":[{\"start\":\"09:00\",\"end\":\"12:00\"}],"
                                + "\"travelMode\":\"WALKING\",\"plannedDurationMin\":60}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("OWNER_ONLY")));
    }

    @Test
    void rejectsDemandWriteForDissolvedGroupWithConflictCode() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(demands.put(eq(7L), eq(11L), any(DemandRequests.Update.class)))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动为只读"));

        mvc.perform(put("/api/v1/groups/11/demand").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"origin\":{\"name\":\"起点\",\"longitude\":120,\"latitude\":36},"
                                + "\"availableTimeSlots\":[{\"start\":\"09:00\",\"end\":\"12:00\"}],"
                                + "\"travelMode\":\"WALKING\",\"plannedDurationMin\":60}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("GROUP_DISSOLVED")));
    }

    @Test
    void preferenceEndpointReturnsOnlyCurrentUsersPreference() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(preferences.get(7L, 11L)).thenReturn(new PreferenceResponses.Detail(11L, 7L,
                new BigDecimal("120"), List.of(), "ANY", "MODERATE", List.of(), null,
                List.of("EVENING"), List.of(), List.of("EVENING"), List.of(), List.of("peanut"),
                List.of(), "ALLERGY_HISTORY", new ObjectMapper().createObjectNode()));

        mvc.perform(get("/api/v1/groups/11/preferences/me").header("Authorization", "Bearer token"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.userId").value(7))
                .andExpect(jsonPath("$.data.cannotEat[0]").value("peanut"))
                .andExpect(jsonPath("$.data.otherUserBudget").doesNotExist());
    }

    @Test
    void preferenceSummaryEndpointReturnsOnlyAggregateProgressAndConflictCategories() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(preferences.getActivitySummary(7L, 11L)).thenReturn(
                new PreferenceResponses.ActivitySummary(11L, 3, 2, 1, List.of("INDOOR_OUTDOOR"),
                        List.of(new PreferenceResponses.MemberDetail(7L, "小明", List.of(), "INDOOR", List.of(),
                                List.of("EVENING"), List.of(), List.of("EVENING"), List.of("NOODLES")))));

        mvc.perform(get("/api/v1/groups/11/preferences/summary").header("Authorization", "Bearer token"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.memberCount").value(3))
                .andExpect(jsonPath("$.data.submittedCount").value(2))
                .andExpect(jsonPath("$.data.conflictCategories[0]").value("INDOOR_OUTDOOR"))
                .andExpect(jsonPath("$.data.sensitiveConstraintMemberCount").value(1))
                .andExpect(jsonPath("$.data.members[0].nickname").value("小明"))
                .andExpect(jsonPath("$.data.members[0].indoorOutdoor").value("INDOOR"))
                .andExpect(jsonPath("$.data.members[0].preferredTimeSlots[0]").value("EVENING"))
                .andExpect(jsonPath("$.data.members[0].cuisinePreferences[0]").value("NOODLES"))
                .andExpect(jsonPath("$.data.members[0].budgetMax").doesNotExist())
                .andExpect(jsonPath("$.data.members[0].cannotEat").doesNotExist())
                .andExpect(jsonPath("$.data.members[0].dislikedFoods").doesNotExist())
                .andExpect(jsonPath("$.data.members[0].consumptionPreference").doesNotExist())
                .andExpect(jsonPath("$.data.userId").doesNotExist())
                .andExpect(jsonPath("$.data.cannotEat").doesNotExist());
    }
}
