package com.tripmate.groups;
import java.time.Instant;
public final class DeliberationResponses { private DeliberationResponses(){} public record Detail(Long id, Long groupId, String status, String topic, Long createdBy, Instant updatedAt){} public record Item(Long id,Integer versionNo,String content,Long actorId,String choice,Instant createdAt){} public record Status(Long id,String status,Instant updatedAt){} }
