package com.tripmate.groups;

import java.time.Instant;
import java.util.List;

public final class DeliberationResponses {
    private DeliberationResponses() {}

    public record Detail(Long id, Long groupId, String status, String topic, Long createdBy,
            Instant updatedAt, List<TopicSnapshot> topics) {
        public Detail(Long id, Long groupId, String status, String topic, Long createdBy, Instant updatedAt) {
            this(id, groupId, status, topic, createdBy, updatedAt, List.of());
        }
    }

    public record TopicSnapshot(Long id, String name, String status, Integer currentVersionNo,
            Long currentVersionId, List<VersionSnapshot> versions, Integer totalMembers) {}

    public record VersionSnapshot(Long id, Integer versionNo, String content, Long createdBy,
            Instant createdAt, String status, List<VoteSnapshot> votes, Integer totalMembers) {}

    public record VoteSnapshot(Long id, Long voterId, String choice, Instant createdAt) {}

    public record Item(Long id, Integer versionNo, String content, Long actorId, String choice, Instant createdAt) {}
    public record Status(Long id, String status, Instant updatedAt) {}
}
