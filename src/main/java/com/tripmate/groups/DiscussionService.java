package com.tripmate.groups;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiscussionService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;
    public DiscussionService(JdbcTemplate jdbc, AuthService auth) { this.jdbc = jdbc; this.auth = auth; }

    public DiscussionResponses.Page messages(Long userId, Long groupId, int page, int size) {
        auth.me(userId); requireReadableMember(userId, groupId);
        int p = Math.max(0, page), s = Math.min(Math.max(1, size), 100);
        List<DiscussionResponses.Message> items = jdbc.query(
                "SELECT id,group_id,sender_id,content,client_message_id,created_at FROM discussion_messages WHERE group_id=? ORDER BY id DESC LIMIT ? OFFSET ?",
                (r, n) -> new DiscussionResponses.Message(r.getLong(1), r.getLong(2), r.getLong(3), r.getString(4), r.getString(5), r.getTimestamp(6).toInstant()),
                groupId, s, p * s);
        Long total = jdbc.queryForObject("SELECT count(*) FROM discussion_messages WHERE group_id=?", Long.class, groupId);
        long count = total == null ? 0 : total;
        return new DiscussionResponses.Page(items, p, s, count, (long) (p + 1) * s < count);
    }

    @Transactional
    public DiscussionResponses.Message send(Long userId, Long groupId, DiscussionRequests.Send request) {
        auth.me(userId); requireMembership(userId, groupId); requireActiveGroup(groupId);
        String content = request.content().trim();
        Long id = jdbc.queryForObject("INSERT INTO discussion_messages(group_id,sender_id,client_message_id,content) VALUES(?,?,?,?) ON CONFLICT(group_id,sender_id,client_message_id) DO UPDATE SET content=discussion_messages.content RETURNING id", Long.class, groupId, userId, request.clientMessageId(), content);
        return jdbc.queryForObject("SELECT id,group_id,sender_id,content,client_message_id,created_at FROM discussion_messages WHERE id=?", (r,n) -> new DiscussionResponses.Message(r.getLong(1),r.getLong(2),r.getLong(3),r.getString(4),r.getString(5),r.getTimestamp(6).toInstant()), id);
    }

    private void requireActiveGroup(Long groupId) {
        String status = jdbc.query("SELECT status FROM travel_groups WHERE id=?", (r, n) -> r.getString(1), groupId).stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在"));
        if (!"ACTIVE".equals(status)) throw new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动为只读");
    }

    private void requireMembership(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "你不是该群成员");
    }

    private void requireReadableMember(Long userId, Long groupId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id=? AND user_id=? AND left_at IS NULL", Integer.class, groupId, userId);
        if (count == null || count == 0) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "群组不存在");
    }
}
