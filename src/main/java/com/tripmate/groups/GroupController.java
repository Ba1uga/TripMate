package com.tripmate.groups;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/groups")
public class GroupController {
    private final GroupService groups;
    private final AuthSessionService sessions;

    public GroupController(GroupService groups, AuthSessionService sessions) {
        this.groups = groups;
        this.sessions = sessions;
    }

    @GetMapping
    public ApiResponse<List<GroupResponses.Summary>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(groups.list(sessions.requireUserId(bearerToken(authorization))));
    }

    @GetMapping("/participating")
    public ApiResponse<List<GroupResponses.ParticipatingSummary>> listParticipating(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(groups.listParticipating(sessions.requireUserId(bearerToken(authorization))));
    }

    @PostMapping
    public ApiResponse<GroupResponses.Summary> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody GroupRequests.Create request) {
        return ApiResponse.ok(groups.create(sessions.requireUserId(bearerToken(authorization)), request));
    }

    @GetMapping("/{groupId}")
    public ApiResponse<GroupResponses.Detail> detail(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId) {
        return ApiResponse.ok(groups.detail(sessions.requireUserId(bearerToken(authorization)), groupId));
    }

    @PatchMapping("/{groupId}")
    public ApiResponse<GroupResponses.Summary> updatePlan(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @Valid @RequestBody GroupRequests.UpdatePlan request) {
        return ApiResponse.ok(groups.updatePlan(sessions.requireUserId(bearerToken(authorization)), groupId, request));
    }

    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        return authorization.substring(7).trim();
    }
}
