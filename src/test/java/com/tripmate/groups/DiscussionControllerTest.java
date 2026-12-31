package com.tripmate.groups;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class DiscussionControllerTest {
    @Mock private DiscussionService discussions;
    @Mock private AuthSessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new DiscussionController(discussions, sessions))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void readsDiscussionForAuthenticatedMember() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(discussions.messages(7L, 11L, 0, 50)).thenReturn(
                new DiscussionResponses.Page(List.of(), 0, 50, 0, false));

        mvc.perform(get("/api/v1/groups/11/discussion")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    void sendsDiscussionMessageWithClientIdempotencyKey() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(discussions.send(eq(7L), eq(11L), any(DiscussionRequests.Send.class))).thenReturn(
                new DiscussionResponses.Message(41L, 11L, 7L, "hello", "retry-key",
                        Instant.parse("2026-12-31T12:00:00Z")));

        mvc.perform(post("/api/v1/groups/11/discussion")
                        .header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"clientMessageId\":\"retry-key\",\"content\":\"hello\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(41))
                .andExpect(jsonPath("$.data.clientMessageId").value("retry-key"));

        verify(discussions).send(eq(7L), eq(11L), any(DiscussionRequests.Send.class));
    }

    @Test
    void dissolvedGroupWritePreservesConflictErrorContract() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(discussions.send(eq(7L), eq(11L), any(DiscussionRequests.Send.class)))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动为只读"));

        mvc.perform(post("/api/v1/groups/11/discussion")
                        .header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"clientMessageId\":\"retry-key\",\"content\":\"hello\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.message").value("GROUP_DISSOLVED: 已解散的活动为只读"));
    }

    @Test
    void nonMemberWritePreservesForbiddenErrorContract() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(discussions.send(eq(7L), eq(11L), any(DiscussionRequests.Send.class)))
                .thenThrow(new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员"));

        mvc.perform(post("/api/v1/groups/11/discussion")
                        .header("Authorization", "Bearer token")
                        .contentType("application/json")
                        .content("{\"clientMessageId\":\"retry-key\",\"content\":\"hello\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.message").value("FORBIDDEN: 你不是该群成员"));
    }
}
