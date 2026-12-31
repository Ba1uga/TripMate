package com.tripmate.groups;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class DayPlanRequests {
    private DayPlanRequests() {}
    public record Vote(@NotBlank @Size(max = 16) String choice) {}
}
