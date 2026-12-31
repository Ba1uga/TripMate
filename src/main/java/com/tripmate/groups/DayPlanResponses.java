package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import java.time.Instant;

public final class DayPlanResponses {
    private DayPlanResponses() {}
    public record Detail(Long id, Long groupId, String status, JsonNode overview, JsonNode conflicts,
                         long votesFor, long votesAgainst, Instant createdAt, Instant confirmedAt) {}
}
