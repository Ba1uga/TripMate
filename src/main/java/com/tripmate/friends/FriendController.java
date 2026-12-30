package com.tripmate.friends;

import com.tripmate.auth.AuthSessionService;
import com.tripmate.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class FriendController {
    private final FriendService friends;
    private final AuthSessionService sessions;

    public FriendController(FriendService friends, AuthSessionService sessions) {
        this.friends = friends;
        this.sessions = sessions;
    }

    @GetMapping("/friends")
    public ApiResponse<List<FriendResponses.Relationship>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(friends.list(currentUser(authorization), status));
    }

    @GetMapping("/users/search")
    public ApiResponse<List<FriendResponses.UserMatch>> search(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam("q") String query) {
        return ApiResponse.ok(friends.search(currentUser(authorization), query));
    }

    @GetMapping("/friend-requests")
    public ApiResponse<List<FriendResponses.Relationship>> listRequests(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestParam(required = false) String direction,
            @RequestParam(defaultValue = "PENDING") String status) {
        return ApiResponse.ok(friends.listRequests(currentUser(authorization), direction, status));
    }

    @PostMapping("/friend-requests")
    public ApiResponse<FriendResponses.Relationship> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody FriendRequests.Create request) {
        return ApiResponse.ok(friends.create(currentUser(authorization), request));
    }

    @PostMapping("/friend-requests/{id}/accept")
    public ApiResponse<FriendResponses.Relationship> accept(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        return ApiResponse.ok(friends.accept(currentUser(authorization), id));
    }

    @PostMapping("/friend-requests/{id}/reject")
    public ApiResponse<FriendResponses.Relationship> reject(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        return ApiResponse.ok(friends.reject(currentUser(authorization), id));
    }

    @DeleteMapping("/friend-requests/{id}")
    public ApiResponse<Void> cancel(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        friends.cancel(currentUser(authorization), id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/friends/{id}")
    public ApiResponse<Void> remove(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id) {
        friends.remove(currentUser(authorization), id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/friends/{id}/remark")
    public ApiResponse<FriendResponses.Relationship> remark(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable Long id, @RequestBody FriendRequests.Remark request) {
        return ApiResponse.ok(friends.remark(currentUser(authorization), id, request.remark()));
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
