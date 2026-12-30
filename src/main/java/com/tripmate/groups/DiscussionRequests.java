package com.tripmate.groups;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class DiscussionRequests {
    private DiscussionRequests() {}
    public record Send(@NotBlank @Size(max = 100) String clientMessageId,
                       @NotBlank @Size(max = 2000) String content) {}
}
