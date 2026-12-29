package com.tripmate.friends;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public final class FriendRequests {
    private FriendRequests() {
    }

    public record Create(@NotNull @Positive Long userId) {
    }
}
