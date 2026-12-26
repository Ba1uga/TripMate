package com.tripmate.friends;

import jakarta.validation.constraints.NotNull;

public final class InvitationRequests {
    private InvitationRequests() {
    }

    public record Create(@NotNull Long userId) {
    }
}
