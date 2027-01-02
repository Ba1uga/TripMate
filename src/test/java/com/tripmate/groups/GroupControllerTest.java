package com.tripmate.groups;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.GlobalExceptionHandler;
import com.tripmate.common.ApiException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class GroupControllerTest {
    @Mock
    private GroupService groups;
    @Mock
    private AuthSessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new GroupController(groups, sessions))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listsGroupsForAuthenticatedUser() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(groups.list(7L)).thenReturn(List.of(summary()));

        mvc.perform(get("/api/v1/groups").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].id").value(11))
                .andExpect(jsonPath("$.data[0].role").value("OWNER"));
    }

    @Test
    void listsOnlyParticipatingActiveGroups() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(9L);
        when(groups.listParticipating(9L)).thenReturn(List.of(new GroupResponses.ParticipatingSummary(
                21L, "京都散步", "京都", LocalDate.of(2027, 10, 22), "ACTIVE", 4, "小艾")));

        mvc.perform(get("/api/v1/groups/participating").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(21))
                .andExpect(jsonPath("$.data[0].ownerName").value("小艾"))
                .andExpect(jsonPath("$.data[0].memberCount").value(4));
    }

    @Test
    void createsGroupAndReturnsOwnerSummary() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(groups.create(eq(7L), any(GroupRequests.Create.class))).thenReturn(summary());

        mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"name\":\"周末看海\",\"targetCity\":\"青岛\",\"travelDate\":\"2027-05-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("周末看海"));
    }

    @Test
    void createsGroupWithNameOnly() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(groups.create(eq(7L), any(GroupRequests.Create.class))).thenReturn(
                new GroupResponses.Summary(12L, "周末出去走走", null, null, "ACTIVE", "OWNER", 1));

        mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"name\":\"周末出去走走\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetCity").doesNotExist())
                .andExpect(jsonPath("$.data.travelDate").doesNotExist());
    }

    @Test
    void rejectsMissingAuthorization() throws Exception {
        when(sessions.requireUserId(null)).thenThrow(new ApiException(
                HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录"));
        mvc.perform(get("/api/v1/groups"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("UNAUTHORIZED: 请先登录"));
    }

    @Test
    void validatesCreatePayload() throws Exception {
        mvc.perform(post("/api/v1/groups").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"name\":\"\",\"targetCity\":\"\",\"travelDate\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("INVALID_REQUEST")));
    }

    @Test
    void returnsGroupDetailWithMembers() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(groups.detail(7L, 11L)).thenReturn(new GroupResponses.Detail(
                11L, "周末看海", "青岛", LocalDate.of(2027, 5, 1), "ACTIVE",
                Instant.parse("2026-12-26T06:00:00Z"), Instant.parse("2026-12-26T06:00:00Z"),
                List.of(new GroupResponses.Member(7L, "alice", "小艾", null, "OWNER",
                        Instant.parse("2026-12-26T06:00:00Z")))));

        mvc.perform(get("/api/v1/groups/11").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(11))
                .andExpect(jsonPath("$.data.members[0].role").value("OWNER"));
    }

    @Test
    void updatesPlanForOwner() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(groups.updatePlan(eq(7L), eq(11L), any(GroupRequests.UpdatePlan.class))).thenReturn(summary());

        mvc.perform(patch("/api/v1/groups/11").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"targetCity\":\"青岛\",\"travelDate\":\"2027-05-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.targetCity").value("青岛"));
    }

    @Test
    void rejectsBlankCityWhenUpdatingPlan() throws Exception {
        mvc.perform(patch("/api/v1/groups/11").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"targetCity\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("INVALID_REQUEST")));
    }

    @Test
    void rejectsPlanUpdateForNonOwnerWithOwnerOnlyCode() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(9L);
        when(groups.updatePlan(eq(9L), eq(11L), any(GroupRequests.UpdatePlan.class)))
                .thenThrow(new ApiException(HttpStatus.FORBIDDEN, "OWNER_ONLY", "仅群主可修改活动计划"));

        mvc.perform(patch("/api/v1/groups/11").header("Authorization", "Bearer token")
                .contentType("application/json")
                        .content("{\"targetCity\":\"青岛\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("OWNER_ONLY")));
    }

    @Test
    void rejectsPlanUpdateForDissolvedGroupWithConflictCode() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(groups.updatePlan(eq(7L), eq(11L), any(GroupRequests.UpdatePlan.class)))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动不能修改计划"));

        mvc.perform(patch("/api/v1/groups/11").header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"targetCity\":\"青岛\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("GROUP_DISSOLVED")));
    }

    private GroupResponses.Summary summary() {
        return new GroupResponses.Summary(11L, "周末看海", "青岛", LocalDate.of(2027, 5, 1),
                "ACTIVE", "OWNER", 1);
    }
}
