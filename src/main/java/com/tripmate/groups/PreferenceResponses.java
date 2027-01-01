package com.tripmate.groups;

import tools.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.List;

public final class PreferenceResponses {
    private PreferenceResponses() {}

    public record Detail(Long groupId, Long userId, BigDecimal budgetMax, List<JsonNode> interests,
                         String indoorOutdoor, String consumptionPreference, List<JsonNode> atmospherePreferences,
                         BigDecimal maxDistanceKm, List<String> preferredTimeSlots,
                          List<JsonNode> dislikedActivities, List<String> availableTimeSlots,
                          List<String> cuisinePreferences, List<String> cannotEat,
                          List<String> dislikedFoods, String dietaryScene, JsonNode preferenceWeights) {}

    public record MemberDetail(Long userId, String nickname, List<JsonNode> interests,
                               String indoorOutdoor, List<JsonNode> atmospherePreferences,
                               List<String> preferredTimeSlots, List<JsonNode> dislikedActivities,
                               List<String> availableTimeSlots, List<String> cuisinePreferences) {}

    public record ActivitySummary(Long groupId, int memberCount, int submittedCount,
                                  int sensitiveConstraintMemberCount,
                                  List<String> conflictCategories, List<MemberDetail> members) {}
}
