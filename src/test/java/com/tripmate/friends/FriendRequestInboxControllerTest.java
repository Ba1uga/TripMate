package com.tripmate.friends;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmate.auth.AuthSessionService;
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

@ExtendWith(MockitoExtension.class)
class FriendRequestInboxControllerTest {
    @Mock
    private FriendRequestInboxService inbox;
    @Mock
    private AuthSessionService sessions;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new FriendRequestInboxController(inbox, sessions))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listsNotificationsWithoutMarkingThemReadAndSupportsExplicitRead() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        FriendResponses.InboxItem item = new FriendResponses.InboxItem(31L, "FRIEND_REQUEST", 19L, 9L, "bob", "小波", null,
                "PENDING", Instant.parse("2027-01-02T08:00:00Z"), null, null);
        when(inbox.list(7L, "UNREAD", "PENDING")).thenReturn(List.of(item));
        when(inbox.markRead(7L, 31L)).thenReturn(new FriendResponses.InboxItem(31L, "FRIEND_REQUEST", 19L, 9L, "bob", "小波", null,
                "PENDING", item.createdAt(), Instant.parse("2027-01-02T08:01:00Z"), null));

        mvc.perform(get("/api/v1/notifications?read=UNREAD&handled=PENDING")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].type").value("FRIEND_REQUEST"))
                .andExpect(jsonPath("$.data[0].notificationId").value(31))
                .andExpect(jsonPath("$.data[0].readAt").doesNotExist())
                .andExpect(jsonPath("$.data[0].handledAt").doesNotExist());

        mvc.perform(post("/api/v1/notifications/31/read").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readAt").exists());

        verify(inbox).list(7L, "UNREAD", "PENDING");
        verify(inbox).markRead(7L, 31L);
    }

    @Test
    void returnsIndependentUnreadAndUnhandledCounts() throws Exception {
        when(sessions.requireUserId("token")).thenReturn(7L);
        when(inbox.counts(7L)).thenReturn(new FriendResponses.NotificationCounts(2, 1));

        mvc.perform(get("/api/v1/notifications/counts").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unread").value(2))
                .andExpect(jsonPath("$.data.unhandled").value(1));
    }
}
