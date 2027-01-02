package com.tripmate.friends;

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
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class InvitationControllerTest {
    @Mock
    private InvitationService invitations;
    @Mock
    private AuthSessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new InvitationController(invitations, sessions))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createsListsAndAcceptsGroupInvitation() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(invitations.create(eq(7L), eq(11L), any(InvitationRequests.Create.class))).thenReturn(invitation("PENDING"));
        when(invitations.accept(7L, 23L)).thenReturn(invitation("ACCEPTED"));
        when(invitations.listIncoming(7L)).thenReturn(List.of(invitation("PENDING")));

        mvc.perform(post("/api/v1/groups/11/invitations").header("Authorization", "Bearer token")
                        .contentType("application/json").content("{\"userId\":9}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.groupId").value(11))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        mvc.perform(get("/api/v1/group-invitations").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(23));
        mvc.perform(post("/api/v1/group-invitations/23/accept").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
        verify(invitations).accept(7L, 23L);
    }

    @Test
    void rejectsDuplicateOrUnavailableInvitation() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(invitations.accept(7L, 23L)).thenThrow(new ApiException(
                HttpStatus.CONFLICT, "INVITATION_UNAVAILABLE", "群邀请不存在、已处理或无权操作"));

        mvc.perform(post("/api/v1/group-invitations/23/accept").header("Authorization", "Bearer token"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("INVITATION_UNAVAILABLE: 群邀请不存在、已处理或无权操作"));
    }

    @Test
    void exposesRejectAndCancelRoutes() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(invitations.reject(7L, 23L)).thenReturn(invitation("REJECTED"));
        when(invitations.cancel(7L, 24L)).thenReturn(invitation("CANCELED"));

        mvc.perform(post("/api/v1/group-invitations/23/reject").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        mvc.perform(post("/api/v1/group-invitations/24/cancel").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"));

        verify(invitations).reject(7L, 23L);
        verify(invitations).cancel(7L, 24L);
    }

    private InvitationResponses.Invitation invitation(String status) {
        return new InvitationResponses.Invitation(23L, 11L, 7L, 9L, status,
                Instant.parse("2026-12-26T06:00:00Z"),
                "PENDING".equals(status) ? null : Instant.parse("2026-12-26T06:01:00Z"));
    }
}
