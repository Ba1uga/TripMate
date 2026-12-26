package com.tripmate.friends;

import jakarta.validation.constraints.NotNull;

public final class FriendRequests {
    private FriendRequests() {
    }

    public record Create(@NotNull Long userId) {
    }
}
