package com.tripmate.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tripmate.common.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.junit.jupiter.api.Test;

class AuthSessionServiceTest {
    @Test
    void createsOpaqueTokenAndRejectsUnknownToken() {
        AuthSessionService sessions = new AuthSessionService();

        String token = sessions.create(42L);

        assertEquals(42L, sessions.requireUserId(token));
        assertThrows(ApiException.class, () -> sessions.requireUserId("unknown"));
    }

    @Test
    void revokeOnlyInvalidatesTheSelectedSessionAndIsIdempotent() {
        AuthSessionService sessions = new AuthSessionService();
        String first = sessions.create(1L);
        String second = sessions.create(2L);

        sessions.revoke(first);
        assertThrows(ApiException.class, () -> sessions.requireUserId(first));
        assertEquals(2L, sessions.requireUserId(second));
        assertDoesNotThrow(() -> sessions.revoke(first));
        assertDoesNotThrow(() -> sessions.revoke(null));
    }

    @Test
    void expiresAtEightHoursAndRejectsUnknownTokenWithoutNullValueFailure() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-26T00:00:00Z"));
        AuthSessionService sessions = new AuthSessionService(clock);
        String token = sessions.create(7L);

        clock.advance(Duration.ofHours(8));

        assertThrows(ApiException.class, () -> sessions.requireUserId(token));
        assertThrows(ApiException.class, () -> sessions.requireUserId("missing"));
    }

    @Test
    void revokingLastDatabaseSessionMarksUserOffline() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<ResultSetExtractor<Long>>any(), eq("token"))).thenReturn(42L);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(42L))).thenReturn(0);
        AuthSessionService sessions = new AuthSessionService(Clock.systemUTC(), jdbc);

        sessions.revoke("token");

        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("DELETE FROM auth_sessions"), eq("token"));
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("UPDATE user_presence SET status = 'OFFLINE'"), eq(42L));
    }

    @Test
    void revokingOneOfSeveralDatabaseSessionsKeepsUserOnline() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.query(anyString(), org.mockito.ArgumentMatchers.<ResultSetExtractor<Long>>any(), eq("token"))).thenReturn(42L);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(42L))).thenReturn(1);
        AuthSessionService sessions = new AuthSessionService(Clock.systemUTC(), jdbc);

        sessions.revoke("token");

        verify(jdbc, never()).update(org.mockito.ArgumentMatchers.contains("UPDATE user_presence SET status = 'OFFLINE'"), eq(42L));
    }

    @Test
    void revokingAllSessionsMarksUserOffline() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthSessionService sessions = new AuthSessionService(Clock.systemUTC(), jdbc);

        sessions.revokeAllForUser(42L);

        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("DELETE FROM auth_sessions WHERE user_id"), eq(42L));
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("UPDATE user_presence SET status = 'OFFLINE'"), eq(42L));
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
