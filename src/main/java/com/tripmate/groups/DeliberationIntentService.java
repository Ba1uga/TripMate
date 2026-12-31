package com.tripmate.groups;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliberationIntentService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final DeliberationIntentProvider provider;
    private final DeliberationService deliberations;

    public DeliberationIntentService(JdbcTemplate jdbc, AuthService auth, DeliberationIntentProvider provider,
            DeliberationService deliberations) {
        this.jdbc = jdbc; this.auth = auth; this.provider = provider; this.deliberations = deliberations;
    }

    @Transactional
    public DeliberationIntentResponses.Suggestion start(Long userId, Long groupId, DeliberationIntentRequests.Start request) {
        auth.me(userId); requireMember(userId, groupId);
        final DeliberationIntentProvider.IntentSuggestion suggestion;
        try {
            suggestion = provider.suggest(new DeliberationIntentProvider.IntentContext(groupId, userId,
                    request.recentMessages() == null ? List.of() : request.recentMessages()));
        } catch (RuntimeException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_INTENT_UNAVAILABLE", "AI 意图服务暂时不可用");
        }
        Long intentId = jdbc.queryForObject("INSERT INTO deliberation_intents(group_id,requester_id,title,summary,options,topic_type) VALUES (?,?,?,?,?::jsonb,?) RETURNING id",
                Long.class, groupId, userId, suggestion.title(), suggestion.summary(), toJson(suggestion.options()), suggestion.topicType());
        return new DeliberationIntentResponses.Suggestion(intentId, suggestion.title(), suggestion.summary(), suggestion.options(),
                "PENDING", Instant.now(), suggestion.topicType());
    }

    @Transactional
    public DeliberationIntentResponses.Confirmation confirm(Long userId, Long groupId, DeliberationIntentRequests.Confirm request) {
        auth.me(userId); requireMember(userId, groupId);
        Long pendingId;
        try {
            pendingId = jdbc.queryForObject("SELECT id FROM deliberation_intents WHERE id=? AND group_id=? AND requester_id=? AND status='PENDING' FOR UPDATE",
                    Long.class, request.intentId(), groupId, userId);
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "INTENT_NOT_PENDING", "意图已确认或不存在");
        }
        if (pendingId == null) throw new ApiException(HttpStatus.CONFLICT, "INTENT_NOT_PENDING", "意图已确认或不存在");
        String topicType = jdbc.queryForObject("SELECT COALESCE(topic_type,'GENERAL') FROM deliberation_intents WHERE id=?", String.class, request.intentId());
        var detail = deliberations.create(userId, groupId, new DeliberationRequests.Create(request.topic(), topicType));
        Long sessionId = jdbc.queryForObject("SELECT id FROM deliberation_sessions WHERE deliberation_id=? ORDER BY id DESC LIMIT 1", Long.class, detail.id());
        int updated = jdbc.update("UPDATE deliberation_intents SET status='CONFIRMED', deliberation_id=? WHERE id=? AND status='PENDING'", detail.id(), request.intentId());
        if (updated != 1) throw new ApiException(HttpStatus.CONFLICT, "INTENT_NOT_PENDING", "意图已确认或不存在");
        return new DeliberationIntentResponses.Confirmation(detail.id(), sessionId, detail.status());
    }

    private String toJson(List<String> options) {
        return options.stream().map(value -> "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private void requireMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员");
    }
}
