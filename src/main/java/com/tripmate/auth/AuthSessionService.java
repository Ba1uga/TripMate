package com.tripmate.auth;

import com.tripmate.common.ApiException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Temporary service-local sessions. Replace with a shared expiring token store before multi-instance deployment. */
@Service
public class AuthSessionService {
    private final Map<String, Long> sessions = new ConcurrentHashMap<>();

    public String create(Long userId) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, userId);
        return token;
    }

    public Long requireUserId(String token) {
        if (token == null || token.isBlank()) {
            throw unauthorized();
        }
        Long userId = sessions.get(token);
        if (userId == null) {
            throw unauthorized();
        }
        return userId;
    }

    private ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录");
    }
}
