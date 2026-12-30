package com.tripmate.groups;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public final class GroupRequests {
    private GroupRequests() {
    }

    public record Create(
            @NotBlank @Size(max = 100) String name,
            String targetCity,
            LocalDate travelDate) {
    }
}
