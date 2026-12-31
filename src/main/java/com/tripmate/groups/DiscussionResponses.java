package com.tripmate.groups;

import java.time.Instant;
import java.util.List;

public final class DiscussionResponses {
    private DiscussionResponses() {}
    public record Message(Long id, Long groupId, Long senderId, String content, String clientMessageId, Instant createdAt) {}
    public record Page(List<Message> items, int page, int size, long total, boolean hasNext) {}
}
