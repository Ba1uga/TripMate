package com.tripmate.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tripmate.common.ApiException;
import org.junit.jupiter.api.Test;

class AuthSessionServiceTest {
    @Test
    void createsOpaqueTokenAndRejectsUnknownToken() {
        AuthSessionService sessions = new AuthSessionService();
        String token = sessions.create(42L);
        assertEquals(42L, sessions.requireUserId(token));
        assertThrows(ApiException.class, () -> sessions.requireUserId("unknown"));
    }
}
