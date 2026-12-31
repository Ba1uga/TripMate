package com.tripmate.groups;

import java.time.Instant;
import java.util.List;

public final class DeliberationIntentResponses {
    private DeliberationIntentResponses() {}
    public record Suggestion(Long intentId, String title, String summary, List<String> options, String status, Instant createdAt) {}
    public record Confirmation(Long deliberationId, Long sessionId, String status) {}
}
