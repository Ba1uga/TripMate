package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

public final class PreferenceRequests {
    private PreferenceRequests() {}

    public record Update(BigDecimal budgetMax, List<JsonNode> interests, String indoorOutdoor,
                         String consumptionPreference, List<JsonNode> atmospherePreferences,
                         @DecimalMin(value = "0.01", inclusive = false) BigDecimal maxDistanceKm,
                         List<String> preferredTimeSlots, List<JsonNode> dislikedActivities,
                         @NotEmpty List<String> availableTimeSlots, List<String> cuisinePreferences,
                         List<String> cannotEat, List<String> dislikedFoods, String dietaryScene,
                         JsonNode preferenceWeights) {}
}
