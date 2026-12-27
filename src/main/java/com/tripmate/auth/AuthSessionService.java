package com.tripmate.auth;

import com.tripmate.common.ApiException;
import java.util.Map;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Temporary service-local sessions. Replace with a shared expiring token store before multi-instance deployment. */
@Service
public class AuthSessionService {
    private static final Duration SESSION_TTL = Duration.ofHours(8);
    private static final Duration CLEANUP_INTERVAL = Duration.ofMinutes(5);
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Clock clock;
    private volatile Instant lastCleanup = Instant.MIN;

    public AuthSessionService() {
        this(Clock.systemUTC());
    }

    public AuthSessionService(Clock clock) {
        this.clock = clock;
    }

    public String create(Long userId) { return create(userId, false); }
    public String create(Long userId, boolean keepSession) {
        cleanupIfDue();
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(userId, Instant.now(clock).plus(keepSession ? Duration.ofDays(30) : SESSION_TTL)));
        return token;
    }

    public Long requireUserId(String token) {
        if (token == null || token.isBlank()) {
            throw unauthorized();
        }
        cleanupIfDue();
        Session session = sessions.get(token);
        if (session == null) {
            throw unauthorized();
        }
        if (!Instant.now(clock).isBefore(session.expiresAt())) {
            sessions.remove(token, session);
            throw unauthorized();
        }
        return session.userId();
    }

    /** Revokes a token if present. Missing/unknown tokens are intentionally idempotent. */
    public void revoke(String token) {
        cleanupIfDue();
        if (token != null && !token.isBlank()) {
            sessions.remove(token);
        }
    }

    public void revokeAllForUser(Long userId) {
        cleanupIfDue();
        sessions.entrySet().removeIf(entry -> entry.getValue().userId().equals(userId));
    }

    private void cleanupIfDue() {
        Instant now = Instant.now(clock);
        if (!lastCleanup.equals(Instant.MIN) && now.isBefore(lastCleanup.plus(CLEANUP_INTERVAL))) {
            return;
        }
        lastCleanup = now;
        sessions.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().expiresAt()));
    }

    private ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录");
    }

    private record Session(Long userId, Instant expiresAt) {}
}
