package com.tripmate.friends;

import java.time.Instant;

public final class InvitationResponses {
    private InvitationResponses() {
    }

    public record Invitation(Long id, Long groupId, Long inviterId, Long inviteeId,
                             String status, Instant createdAt, Instant respondedAt) {
    }
}
