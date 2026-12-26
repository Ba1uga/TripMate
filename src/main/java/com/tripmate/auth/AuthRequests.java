package com.tripmate.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthRequests {
    private AuthRequests() {
    }

    public record Register(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(max = 50) String nickname,
            @Size(max = 1000) String avatarUrl) {
    }

    public record Login(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Size(max = 128) String password) {
    }
}
