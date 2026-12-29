package com.tripmate.friends;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class FriendRequests {
    private FriendRequests() {
    }

    public record Create(@NotNull @Positive Long userId) {
    }
    public record Remark(@Size(max = 50) String remark) {
    }
}
