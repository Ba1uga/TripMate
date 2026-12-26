package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.List;

public final class DemandResponses {
    private DemandResponses() {}

    public record Detail(Long groupId, Long version, DemandRequests.Origin origin,
                         List<JsonNode> availableTimeSlots, List<String> activityAreas,
                         String travelMode, Integer plannedDurationMin, BigDecimal budgetMin,
                         BigDecimal budgetMax, List<Long> participantIds) {}
}
