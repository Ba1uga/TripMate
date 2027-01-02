package com.tripmate.groups;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiException;
import com.tripmate.common.GlobalExceptionHandler;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class DeliberationControllerTest {
    @Mock DeliberationService service;
    @Mock DeliberationIntentService intentService;
    @Mock AuthSessionService sessions;
    MockMvc mvc;

    @BeforeEach void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DeliberationController(service, sessions, intentService))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test void startsPendingIntentWithoutOpeningDeliberation() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(intentService.start(eq(7L), eq(11L), any())).thenReturn(
                new DeliberationIntentResponses.Suggestion(9L, "确认协商议题", "根据群聊整理", java.util.List.of("周末去哪"), "PENDING", Instant.parse("2026-12-30T00:00:00Z")));
        mvc.perform(post("/api/v1/groups/11/deliberations/intent").header("Authorization", "Bearer t")
                .contentType("application/json").content("{\"recentMessages\":[\"周末去哪\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.intentId").value(9))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test void confirmsIntentIntoSharedSession() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(intentService.confirm(eq(7L), eq(11L), any())).thenReturn(new DeliberationIntentResponses.Confirmation(3L, 4L, "DRAFT"));
        mvc.perform(post("/api/v1/groups/11/deliberations/intent/confirm").header("Authorization", "Bearer t")
                .contentType("application/json").content("{\"intentId\":9,\"topic\":\"周末去哪\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.deliberationId").value(3))
                .andExpect(jsonPath("$.data.sessionId").value(4));
    }

    @Test void createsDeliberationForMember() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(service.create(eq(7L), eq(11L), any())).thenReturn(detail("OPEN"));
        mvc.perform(post("/api/v1/groups/11/deliberations").header("Authorization", "Bearer t")
                .contentType("application/json").content("{\"topic\":\"周末去哪\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("OPEN"));
    }

    @Test void rejectsInvalidStateContract() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(service.state(eq(7L), eq(11L), eq(3L), any())).thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "状态无效"));
        mvc.perform(patch("/api/v1/groups/11/deliberations/3/state").header("Authorization", "Bearer t")
                .contentType("application/json").content("{\"status\":\"BROKEN\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test void returnsNotFoundWhenServiceCannotFindDeliberation() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(service.get(7L, 11L, 404L)).thenThrow(new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "议题不存在"));
        mvc.perform(get("/api/v1/groups/11/deliberations/404").header("Authorization", "Bearer t"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("NOT_FOUND: 议题不存在"));
    }

    @Test void listsDeliberationsForGroup() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(service.list(7L, 11L)).thenReturn(List.of(detail("OPEN")));
        mvc.perform(get("/api/v1/groups/11/deliberations").header("Authorization", "Bearer t"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(3))
                .andExpect(jsonPath("$.data[0].topic").value("周末去哪"));
    }

    @Test void rejectsMissingAuthorization() throws Exception {
        when(sessions.requireUserId(null)).thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录"));
        mvc.perform(get("/api/v1/groups/11/deliberations/3"))
                .andExpect(status().isUnauthorized());
    }

    @Test void rejectsBlankTopicPayload() throws Exception {
        mvc.perform(post("/api/v1/groups/11/deliberations").header("Authorization", "Bearer t")
                .contentType("application/json").content("{\"topic\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test void createsVersionWithIdempotencyHeader() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(service.addVersion(7L, 11L, 3L, 5L, "{\"name\":\"西湖\"}", null, "version-retry-1"))
                .thenReturn(new DeliberationResponses.Item(8L, 1, "{\"name\":\"西湖\"}", 7L, null,
                        Instant.parse("2026-12-30T00:00:00Z")));
        mvc.perform(post("/api/v1/groups/11/deliberations/3/topics/5/versions")
                        .header("Authorization", "Bearer t").header("Idempotency-Key", "version-retry-1")
                        .contentType("application/json")
                        .content("{\"content\":\"{\\\"name\\\":\\\"西湖\\\"}\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(8))
                .andExpect(jsonPath("$.data.versionNo").value(1));
        verify(service).addVersion(7L, 11L, 3L, 5L, "{\"name\":\"西湖\"}", null, "version-retry-1");
    }

    @Test void castsVoteWithIdempotencyHeader() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(service.vote(7L, 11L, 3L, 5L, 8L, "FOR", null, "vote-retry-1"))
                .thenReturn(new DeliberationResponses.Item(12L, null, null, 7L, "FOR",
                        Instant.parse("2026-12-30T00:00:00Z")));
        mvc.perform(post("/api/v1/groups/11/deliberations/3/topics/5/votes/8")
                        .header("Authorization", "Bearer t").header("Idempotency-Key", "vote-retry-1")
                        .contentType("application/json").content("{\"choice\":\"FOR\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(12))
                .andExpect(jsonPath("$.data.choice").value("FOR"));
        verify(service).vote(7L, 11L, 3L, 5L, 8L, "FOR", null, "vote-retry-1");
    }

    @Test void confirmsVersionWithIdempotencyHeader() throws Exception {
        when(sessions.requireUserId("t")).thenReturn(7L);
        when(service.confirmVersion(7L, 11L, 3L, 5L, 8L))
                .thenReturn(new DeliberationResponses.Status(5L, "RESOLVED", Instant.parse("2026-12-30T00:00:00Z")));
        mvc.perform(post("/api/v1/groups/11/deliberations/3/topics/5/versions/8/confirm")
                        .header("Authorization", "Bearer t").header("Idempotency-Key", "confirm-retry-1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));
        verify(service).confirmVersion(7L, 11L, 3L, 5L, 8L);
    }

    private DeliberationResponses.Detail detail(String state) {
        return new DeliberationResponses.Detail(3L, 11L, state, "周末去哪", 7L, Instant.parse("2026-12-30T00:00:00Z"));
    }
}
