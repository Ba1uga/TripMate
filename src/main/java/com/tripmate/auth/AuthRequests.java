package com.tripmate.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthRequests {
    private AuthRequests() {
    }

    public record Register(@NotBlank @Size(max = 50) String username,
            @NotBlank @Size(min = 8, max = 64) String password,
            @NotBlank @Size(min = 2, max = 24) String nickname,
            @NotBlank String code, boolean agree, @Size(max = 1000) String avatarUrl) {
    }

    public record Login(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Size(max = 128) String password, boolean keepSession) {
    }

    public record SendCode(@NotBlank @Size(max = 50) String username, @NotBlank String purpose) {}
    public record CodeLogin(@NotBlank @Size(max = 50) String username, @NotBlank String code, boolean keepSession) {}
    public record PasswordVerify(@NotBlank @Size(max = 50) String username, @NotBlank String code) {}
    public record PasswordReset(@NotBlank @Size(max = 50) String username, @NotBlank String resetToken,
            @NotBlank @Size(min = 8, max = 64) String password) {}
}
