package com.tripmate.groups;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class GroupResponses {
    private GroupResponses() {
    }

    public record Summary(Long id, String name, String targetCity, LocalDate travelDate,
                          String status, String role, int memberCount) {
    }

    public record ParticipatingSummary(Long id, String name, String targetCity, LocalDate travelDate,
                                       String status, int memberCount, String ownerName) {
    }

    public record Member(Long userId, String username, String nickname, String avatarUrl,
                         String role, Instant joinedAt) {
    }

    public record Detail(Long id, String name, String targetCity, LocalDate travelDate,
                          String status, Instant createdAt, Instant updatedAt,
                          List<Member> members) {
    }
}
