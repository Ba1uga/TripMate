package com.tripmate.friends;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class FriendRequestInboxController {
    private final FriendRequestInboxService inbox;
    private final AuthSessionService sessions;

    public FriendRequestInboxController(FriendRequestInboxService inbox, AuthSessionService sessions) {
        this.inbox = inbox;
        this.sessions = sessions;
    }

    @GetMapping
    public ApiResponse<List<FriendResponses.InboxItem>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String read,
            @RequestParam(required = false) String handled) {
        return ApiResponse.ok(inbox.list(currentUser(authorization), read, handled));
    }

    @GetMapping("/counts")
    public ApiResponse<FriendResponses.NotificationCounts> counts(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(inbox.counts(currentUser(authorization)));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<FriendResponses.InboxItem> markRead(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        return ApiResponse.ok(inbox.markRead(currentUser(authorization), id));
    }

    private Long currentUser(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return sessions.requireUserId(null);
        }
        return sessions.requireUserId(authorization.substring(7).trim());
    }
}
