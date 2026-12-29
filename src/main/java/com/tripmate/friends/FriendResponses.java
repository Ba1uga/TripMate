package com.tripmate.friends;

import java.time.Instant;

public final class FriendResponses {
    private FriendResponses() {
    }

    public record Relationship(Long id, Long userId, String username, String nickname,
                                String avatarUrl, String status, Long requesterId,
                                Long addresseeId, Instant createdAt, Instant respondedAt) {
    }

    public record UserMatch(Long userId, String username, String nickname, String avatarUrl,
                            Long relationshipId, String status, Long requesterId, Long addresseeId) {
    }
}
