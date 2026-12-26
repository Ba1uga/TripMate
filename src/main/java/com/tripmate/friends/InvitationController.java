package com.tripmate.friends;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class InvitationController {
    private final InvitationService invitations;
    private final AuthSessionService sessions;

    public InvitationController(InvitationService invitations, AuthSessionService sessions) {
        this.invitations = invitations;
        this.sessions = sessions;
    }

    @PostMapping("/groups/{groupId}/invitations")
    public ApiResponse<InvitationResponses.Invitation> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @Valid @RequestBody InvitationRequests.Create request) {
        return ApiResponse.ok(invitations.create(currentUser(authorization), groupId, request));
    }

    @GetMapping("/group-invitations")
    public ApiResponse<List<InvitationResponses.Invitation>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(invitations.listIncoming(currentUser(authorization)));
    }

    @PostMapping("/group-invitations/{id}/accept")
    public ApiResponse<InvitationResponses.Invitation> accept(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        return ApiResponse.ok(invitations.accept(currentUser(authorization), id));
    }

    @PostMapping("/group-invitations/{id}/reject")
    public ApiResponse<InvitationResponses.Invitation> reject(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        return ApiResponse.ok(invitations.reject(currentUser(authorization), id));
    }

    @PostMapping("/group-invitations/{id}/cancel")
    public ApiResponse<InvitationResponses.Invitation> cancel(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        return ApiResponse.ok(invitations.cancel(currentUser(authorization), id));
    }

    private Long currentUser(String authorization) {
        return sessions.requireUserId(bearerToken(authorization));
    }

    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        return authorization.substring(7).trim();
    }
}
