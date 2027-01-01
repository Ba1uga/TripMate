package com.tripmate.groups;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/groups/{groupId}")
public class DemandPreferenceController {
    private final DemandService demands;
    private final PreferenceService preferences;
    private final AuthSessionService sessions;

    public DemandPreferenceController(DemandService demands, PreferenceService preferences, AuthSessionService sessions) {
        this.demands = demands; this.preferences = preferences; this.sessions = sessions;
    }

    @GetMapping("/demand")
    public ApiResponse<DemandResponses.Detail> getDemand(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId) {
        return ApiResponse.ok(demands.get(sessions.requireUserId(token(authorization)), groupId));
    }

    @GetMapping("/plan")
    public ApiResponse<DemandResponses.Detail> getPlan(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId) {
        return ApiResponse.ok(demands.get(sessions.requireUserId(token(authorization)), groupId));
    }

    @PutMapping("/demand")
    public ApiResponse<DemandResponses.Detail> putDemand(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId, @Valid @RequestBody DemandRequests.Update request) {
        return ApiResponse.ok(demands.put(sessions.requireUserId(token(authorization)), groupId, request));
    }

    @PutMapping("/plan")
    public ApiResponse<DemandResponses.Detail> putPlan(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId, @Valid @RequestBody DemandRequests.Update request) {
        return ApiResponse.ok(demands.put(sessions.requireUserId(token(authorization)), groupId, request));
    }

    @GetMapping("/preferences/me")
    public ApiResponse<PreferenceResponses.Detail> getPreference(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId) {
        return ApiResponse.ok(preferences.get(sessions.requireUserId(token(authorization)), groupId));
    }

    @GetMapping("/preferences/summary")
    public ApiResponse<PreferenceResponses.ActivitySummary> getPreferenceSummary(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId) {
        return ApiResponse.ok(preferences.getActivitySummary(sessions.requireUserId(token(authorization)), groupId));
    }

    @PutMapping("/preferences/me")
    public ApiResponse<PreferenceResponses.Detail> putPreference(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization, @PathVariable Long groupId, @Valid @RequestBody PreferenceRequests.Update request) {
        return ApiResponse.ok(preferences.put(sessions.requireUserId(token(authorization)), groupId, request));
    }

    private String token(String authorization) { return authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7) ? authorization.substring(7).trim() : null; }
}
