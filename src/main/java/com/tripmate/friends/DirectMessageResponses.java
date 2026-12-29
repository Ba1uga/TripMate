package com.tripmate.friends;
import java.time.Instant; import java.util.List;
public final class DirectMessageResponses { private DirectMessageResponses(){} public record Conversation(Long id,Long otherUserId,String otherNickname,Instant updatedAt,Long lastMessageId,String lastContent,boolean muted,boolean pinned){ } public record Message(Long id,Long conversationId,Long senderId,String content,String clientMessageId,Instant createdAt){} public record Preference(boolean muted,boolean pinned){} public record Page(List<Message> items,int page,int size){} }
