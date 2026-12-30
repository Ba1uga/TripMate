package com.tripmate.groups;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/groups/{groupId}")
public class DiscussionController {
    private final DiscussionService discussions;
    private final AuthSessionService sessions;
    public DiscussionController(DiscussionService discussions, AuthSessionService sessions) { this.discussions = discussions; this.sessions = sessions; }
    @GetMapping({"/discussion", "/messages"})
    public ApiResponse<DiscussionResponses.Page> messages(@RequestHeader(value=HttpHeaders.AUTHORIZATION,required=false) String authorization, @PathVariable Long groupId, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="50") int size) {
        return ApiResponse.ok(discussions.messages(sessions.requireUserId(token(authorization)), groupId, page, size));
    }

    @GetMapping("/discussion/messages")
    public ApiResponse<DiscussionResponses.Page> messagesV2(@RequestHeader(value=HttpHeaders.AUTHORIZATION,required=false) String authorization, @PathVariable Long groupId, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="50") int size) {
        return ApiResponse.ok(discussions.messages(sessions.requireUserId(token(authorization)), groupId, page, size));
    }
    @PostMapping("/discussion")
    public ApiResponse<DiscussionResponses.Message> send(@RequestHeader(value=HttpHeaders.AUTHORIZATION,required=false) String authorization, @PathVariable Long groupId, @Valid @RequestBody DiscussionRequests.Send request) {
        return ApiResponse.ok(discussions.send(sessions.requireUserId(token(authorization)), groupId, request));
    }
    private String token(String authorization) { if (authorization == null || !authorization.regionMatches(true,0,"Bearer ",0,7)) return null; return authorization.substring(7).trim(); }
}
