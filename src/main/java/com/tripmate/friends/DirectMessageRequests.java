package com.tripmate.friends;
import jakarta.validation.constraints.*;
public final class DirectMessageRequests { private DirectMessageRequests(){} public record CreateConversation(@NotNull Long userId){} public record Send(@NotBlank @Size(max=100) String clientMessageId,@NotBlank @Size(max=4000) String content){} public record Read(@NotNull Long messageId){} public record Preference(boolean muted, boolean pinned){} }
