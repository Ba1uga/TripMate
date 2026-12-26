package com.tripmate.auth;

public final class AuthResponses {
    private AuthResponses() {
    }

    /** tokenType makes the current in-memory, single-instance scope explicit to API clients. */
    public record Authenticated(String token, String tokenType, UserView user) {
    }
}
