package com.tripmate.groups;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/groups/{groupId}/day-plans")
public class DayPlanController {
    private final DayPlanService plans;
    private final AuthSessionService sessions;
    public DayPlanController(DayPlanService plans, AuthSessionService sessions) { this.plans = plans; this.sessions = sessions; }
    @PostMapping
    public ApiResponse<DayPlanResponses.Detail> generate(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId) {
        return ApiResponse.ok(plans.generate(userId(authorization), groupId));
    }
    @GetMapping("/{id}")
    public ApiResponse<DayPlanResponses.Detail> get(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId, @PathVariable Long id) {
        return ApiResponse.ok(plans.get(userId(authorization), groupId, id));
    }
    @GetMapping("/latest")
    public ApiResponse<DayPlanResponses.Detail> latest(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId) {
        return ApiResponse.ok(plans.latest(userId(authorization), groupId));
    }
    @PostMapping("/{id}/votes")
    public ApiResponse<DayPlanResponses.Detail> vote(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId, @PathVariable Long id, @Valid @RequestBody DayPlanRequests.Vote request) {
        return ApiResponse.ok(plans.vote(userId(authorization), groupId, id, request));
    }
    private Long userId(String authorization) {
        String token = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7) ? authorization.substring(7).trim() : null;
        return sessions.requireUserId(token);
    }
}
