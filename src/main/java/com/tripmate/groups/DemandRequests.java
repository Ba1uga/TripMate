package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;

public final class DemandRequests {
    private DemandRequests() {}

    public record Origin(@NotBlank String name, @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
                         @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude) {}

    public record Update(@NotNull @Valid Origin origin, @NotEmpty List<JsonNode> availableTimeSlots,
                         List<String> activityAreas, @NotBlank String travelMode,
                         @NotNull @Positive Integer plannedDurationMin, BigDecimal budgetMin,
                         BigDecimal budgetMax, List<Long> participantIds, Long version) {}
}
