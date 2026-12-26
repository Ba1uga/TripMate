package com.tripmate.auth;

public record UserView(Long id, String username, String nickname, String avatarUrl, String status) {
}
