package com.tripmate.groups;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class DeliberationIntentRequests {
    private DeliberationIntentRequests() {}
    public record Start(@Size(max = 20) List<@NotBlank @Size(max = 500) String> recentMessages) {}
    public record Confirm(@NotNull Long intentId, @NotBlank @Size(max = 200) String topic) {}
}
