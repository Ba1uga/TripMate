package com.tripmate.groups;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/groups/{groupId}/deliberations")
public class DeliberationController {
    private final DeliberationService service;
    private final AuthSessionService sessions;
    private final DeliberationIntentService intentService;

    @Autowired
    public DeliberationController(DeliberationService service, AuthSessionService sessions, DeliberationIntentService intentService) {
        this.service = service;
        this.sessions = sessions;
        this.intentService = intentService;
    }

    public DeliberationController(DeliberationService service, AuthSessionService sessions) {
        this(service, sessions, null);
    }

    @PostMapping("/intent")
    public ApiResponse<DeliberationIntentResponses.Suggestion> startIntent(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @Valid @RequestBody DeliberationIntentRequests.Start request) {
        return ApiResponse.ok(intentService.start(userId(authorization), groupId, request));
    }

    @PostMapping("/intent/confirm")
    public ApiResponse<DeliberationIntentResponses.Confirmation> confirmIntent(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @Valid @RequestBody DeliberationIntentRequests.Confirm request) {
        return ApiResponse.ok(intentService.confirm(userId(authorization), groupId, request));
    }

    private Long userId(String authorization) {
        String token = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7).trim() : null;
        return sessions.requireUserId(token);
    }

    @PostMapping
    public ApiResponse<DeliberationResponses.Detail> create(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @Valid @RequestBody DeliberationRequests.Create request) {
        return ApiResponse.ok(service.create(userId(authorization), groupId, request));
    }

    @GetMapping("/{id}")
    public ApiResponse<DeliberationResponses.Detail> get(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @PathVariable Long id) {
        return ApiResponse.ok(service.get(userId(authorization), groupId, id));
    }

    @GetMapping
    public ApiResponse<List<DeliberationResponses.Detail>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId) {
        return ApiResponse.ok(service.list(userId(authorization), groupId));
    }

    @PatchMapping("/{id}/state")
    public ApiResponse<DeliberationResponses.Detail> state(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @PathVariable Long id, @Valid @RequestBody DeliberationRequests.State request) {
        return ApiResponse.ok(service.state(userId(authorization), groupId, id, request));
    }

    @PostMapping("/{id}/topics")
    public ApiResponse<DeliberationResponses.Item> topic(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @PathVariable Long id, @Valid @RequestBody DeliberationRequests.Topic request) {
        return ApiResponse.ok(service.addTopic(userId(authorization), groupId, id, request.name(), request.topicType()));
    }

    @PatchMapping("/{id}/session/state")
    public ApiResponse<DeliberationResponses.Status> sessionState(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @PathVariable Long id, @Valid @RequestBody DeliberationRequests.SessionState request) {
        return ApiResponse.ok(service.sessionState(userId(authorization), groupId, id, request.status()));
    }

    @PatchMapping("/{id}/topics/{topicId}/state")
    public ApiResponse<DeliberationResponses.Status> topicState(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @PathVariable Long id, @PathVariable Long topicId,
            @Valid @RequestBody DeliberationRequests.TopicState request) {
        return ApiResponse.ok(service.topicState(userId(authorization), groupId, id, topicId, request.status()));
    }

    @PostMapping("/{id}/topics/{topicId}/versions")
    public ApiResponse<DeliberationResponses.Item> version(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @PathVariable Long groupId, @PathVariable Long id, @PathVariable Long topicId,
            @Valid @RequestBody DeliberationRequests.Version request) {
        return ApiResponse.ok(service.addVersion(userId(authorization), groupId, id, topicId, request.content(), request.expectedVersionNo(), idempotencyKey));
    }

    @PostMapping("/{id}/topics/{topicId}/versions/{versionId}/confirm")
    public ApiResponse<DeliberationResponses.Status> confirmVersion(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long groupId, @PathVariable Long id, @PathVariable Long topicId, @PathVariable Long versionId) {
        return ApiResponse.ok(service.confirmVersion(userId(authorization), groupId, id, topicId, versionId));
    }

    @PostMapping("/{id}/topics/{topicId}/votes/{versionId}")
    public ApiResponse<DeliberationResponses.Item> vote(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @PathVariable Long groupId, @PathVariable Long id, @PathVariable Long topicId, @PathVariable Long versionId,
            @Valid @RequestBody DeliberationRequests.Vote request) {
        return ApiResponse.ok(service.vote(userId(authorization), groupId, id, topicId, versionId, request.choice(), request.expectedVersionNo(), idempotencyKey));
    }
}
