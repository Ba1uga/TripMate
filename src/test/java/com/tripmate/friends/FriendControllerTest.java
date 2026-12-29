package com.tripmate.friends;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class FriendControllerTest {
    @Mock
    private FriendService friends;
    @Mock
    private AuthSessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new FriendController(friends, sessions))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createsAndAcceptsFriendRequest() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(friends.create(eq(7L), any(FriendRequests.Create.class))).thenReturn(relationship("PENDING"));
        when(friends.accept(7L, 19L)).thenReturn(relationship("ACCEPTED"));

        mvc.perform(post("/api/v1/friend-requests").header("Authorization", "Bearer token")
                        .contentType("application/json").content("{\"userId\":9}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.userId").value(9));
        mvc.perform(post("/api/v1/friend-requests/19/accept").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
    }

    @Test
    void listsFriendRelationshipsAndCancelsPendingRequest() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(friends.list(7L, "ACCEPTED")).thenReturn(List.of(relationship("ACCEPTED")));

        mvc.perform(get("/api/v1/friends?status=ACCEPTED").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("ACCEPTED"));
        mvc.perform(delete("/api/v1/friend-requests/19").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").doesNotExist());
        verify(friends).cancel(7L, 19L);
    }

    @Test
    void searchesPublicProfilesAndListsIncomingRequests() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(friends.search(7L, "bob")).thenReturn(List.of(
                new FriendResponses.UserMatch(9L, "bob", "小波", null, 19L, "PENDING", 9L, 7L)));
        when(friends.listRequests(7L, "INCOMING", "PENDING")).thenReturn(List.of(relationship("PENDING")));

        mvc.perform(get("/api/v1/users/search").param("q", "bob").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].userId").value(9))
                .andExpect(jsonPath("$.data[0].relationshipId").value(19))
                .andExpect(jsonPath("$.data[0].email").doesNotExist());
        mvc.perform(get("/api/v1/friend-requests").param("direction", "INCOMING").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("PENDING"));
    }

    @Test
    void removesFriendByAuthenticatedRelationshipId() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);

        mvc.perform(delete("/api/v1/friends/19").header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
        verify(friends).remove(7L, 19L);
    }

    @Test
    void mapsConflictingRequestToConflict() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(friends.create(eq(7L), any(FriendRequests.Create.class))).thenThrow(new ApiException(
                HttpStatus.CONFLICT, "FRIEND_REQUEST_EXISTS", "好友申请或好友关系已存在"));

        mvc.perform(post("/api/v1/friend-requests").header("Authorization", "Bearer token")
                        .contentType("application/json").content("{\"userId\":9}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("FRIEND_REQUEST_EXISTS: 好友申请或好友关系已存在"));
    }

    @Test
    void rejectsMissingAuthorizationAndInvalidRequestPayload() throws Exception {
        when(sessions.requireUserId(null)).thenThrow(new ApiException(
                HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录"));

        mvc.perform(get("/api/v1/friends"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("UNAUTHORIZED: 请先登录"));
        mvc.perform(post("/api/v1/friend-requests").header("Authorization", "Bearer token")
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("INVALID_REQUEST")));
    }

    private FriendResponses.Relationship relationship(String status) {
        return new FriendResponses.Relationship(19L, 9L, "bob", "小波", null, status,
                7L, 9L, Instant.parse("2026-12-26T06:00:00Z"),
                "PENDING".equals(status) ? null : Instant.parse("2026-12-26T06:01:00Z"));
    }
}
