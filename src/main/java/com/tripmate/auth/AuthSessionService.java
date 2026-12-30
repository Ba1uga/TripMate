package com.tripmate.auth;

import com.tripmate.common.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.sql.Timestamp;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

/** Temporary service-local sessions. Replace with a shared expiring token store before multi-instance deployment. */
@Service
public class AuthSessionService {
    private static final Duration SESSION_TTL = Duration.ofHours(8);
    private static final Duration CLEANUP_INTERVAL = Duration.ofMinutes(5);
    private final Clock clock;
    private final JdbcTemplate jdbc;
    private final Map<String, Session> fallbackSessions = new ConcurrentHashMap<>();

    public AuthSessionService() {
        this(Clock.systemUTC(), null);
    }

    @Autowired
    public AuthSessionService(JdbcTemplate jdbc) {
        this(Clock.systemUTC(), jdbc);
    }

    public AuthSessionService(Clock clock, JdbcTemplate jdbc) {
        this.clock = clock;
        this.jdbc = jdbc;
    }
    public AuthSessionService(Clock clock) { this(clock, null); }

    public String create(Long userId) { return create(userId, false); }
    public String create(Long userId, boolean keepSession) {
        String token = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now(clock).plus(keepSession ? Duration.ofDays(30) : SESSION_TTL);
        if (jdbc != null) jdbc.update("INSERT INTO auth_sessions(token,user_id,expires_at) VALUES (?,?,?)", token, userId, Timestamp.from(expiresAt));
        else fallbackSessions.put(token, new Session(userId, expiresAt));
        return token;
    }

    public Long requireUserId(String token) {
        if (token == null || token.isBlank()) {
            throw unauthorized();
        }
        Session session = fallbackSessions.get(token);
        if (jdbc == null && session != null && !session.expiresAt().isAfter(Instant.now(clock))) {
            fallbackSessions.remove(token, session);
            session = null;
        }
        Long userId = jdbc == null ? (session == null ? null : session.userId()) : jdbc.query("SELECT user_id FROM auth_sessions WHERE token = ? AND expires_at > CURRENT_TIMESTAMP", rs -> rs.next() ? rs.getLong(1) : null, token);
        if (userId == null) {
            throw unauthorized();
        }
        if (jdbc != null) {
            jdbc.update("INSERT INTO user_presence(user_id,last_seen_at,status) VALUES (?,CURRENT_TIMESTAMP,'ONLINE') ON CONFLICT (user_id) DO UPDATE SET last_seen_at = EXCLUDED.last_seen_at, status = 'ONLINE'", userId);
        }
        return userId;
    }

    /** Revokes a token if present. Missing/unknown tokens are intentionally idempotent. */
    public void revoke(String token) {
        if (token == null || token.isBlank()) return;
        Long userId = jdbc == null ? null : jdbc.query("SELECT user_id FROM auth_sessions WHERE token = ?", rs -> rs.next() ? rs.getLong(1) : null, token);
        if (jdbc != null && userId != null) jdbc.update("DELETE FROM auth_sessions WHERE token = ?", token);
        if (jdbc == null) {
            Session removed = fallbackSessions.remove(token);
            if (removed != null) userId = removed.userId();
        }
        markOfflineIfNoActiveSessions(userId);
    }

    public void revokeAllForUser(Long userId) {
        if (jdbc != null) {
            jdbc.update("DELETE FROM auth_sessions WHERE user_id = ?", userId);
            markOffline(userId);
        } else {
            fallbackSessions.entrySet().removeIf(e -> e.getValue().userId().equals(userId));
        }
    }

    private void markOfflineIfNoActiveSessions(Long userId) {
        if (userId == null || jdbc == null) return;
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM auth_sessions WHERE user_id = ? AND expires_at > CURRENT_TIMESTAMP", Integer.class, userId);
        if (count != null && count == 0) markOffline(userId);
    }

    private void markOffline(Long userId) {
        jdbc.update("UPDATE user_presence SET status = 'OFFLINE', last_seen_at = CURRENT_TIMESTAMP WHERE user_id = ?", userId);
    }

    private ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录");
    }

    private record Session(Long userId, Instant expiresAt) {}

}
