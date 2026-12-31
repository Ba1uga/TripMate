package com.tripmate.groups;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class DeliberationRequests {
    private DeliberationRequests() {}

    public record Create(@NotBlank @Size(max = 200) String topic, @Size(max = 32) String topicType) {
        public Create(String topic) { this(topic, null); }
    }
    public record State(@NotBlank @Size(max = 16) String status) {}
    public record Version(@NotBlank String content) {}
    public record Vote(@NotBlank @Size(max = 16) String choice) {}
    public record Topic(@NotBlank @Size(max = 200) String name, @Size(max = 32) String topicType) {
        public Topic(String name) { this(name, null); }
    }
    public record ConfirmVersion(Long versionId) {}
    public record SessionState(@NotBlank @Size(max = 16) String status) {}
    public record TopicState(@NotBlank @Size(max = 16) String status) {}
}
