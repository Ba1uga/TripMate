package com.tripmate.friends;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationService {
    private final JdbcTemplate jdbc;
    private final AuthService auth;

    public InvitationService(JdbcTemplate jdbc, AuthService auth) {
        this.jdbc = jdbc;
        this.auth = auth;
    }

    @Transactional
    public InvitationResponses.Invitation create(Long inviterId, Long groupId, InvitationRequests.Create request) {
        auth.me(inviterId);
        requireActiveGroup(groupId);
        requireActiveMember(groupId, inviterId, "邀请人不是该群当前成员");
        Long inviteeId = request.userId();
        if (inviterId.equals(inviteeId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_INVITE_SELF", "不能邀请自己");
        }
        requireActiveUser(inviteeId);
        requireAcceptedFriendship(inviterId, inviteeId);
        if (isActiveMember(groupId, inviteeId)) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_MEMBER", "目标用户已在群内");
        }
        Long id = jdbc.queryForObject("""
                INSERT INTO group_invitations (group_id, inviter_id, invitee_id)
                VALUES (?, ?, ?)
                ON CONFLICT (group_id, invitee_id) WHERE status = 'PENDING'
                DO UPDATE SET id = group_invitations.id
                RETURNING id
                """, Long.class, groupId, inviterId, inviteeId);
        return find(id, inviteeId);
    }

    public List<InvitationResponses.Invitation> listIncoming(Long inviteeId) {
        auth.me(inviteeId);
        return jdbc.query("""
                SELECT id, group_id, inviter_id, invitee_id, status, created_at, responded_at
                FROM group_invitations WHERE invitee_id = ? ORDER BY created_at DESC, id DESC
                """, this::map, inviteeId);
    }

    @Transactional
    public InvitationResponses.Invitation accept(Long inviteeId, Long invitationId) {
        auth.me(inviteeId);
        InvitationRow invitation = findForActor(invitationId, inviteeId);
        if (!inviteeId.equals(invitation.inviteeId())) {
            throw invitationUnavailable(invitationId, "群邀请不存在、已处理或无权操作");
        }
        if ("ACCEPTED".equals(invitation.status())) {
            return find(invitationId, inviteeId);
        }
        if (!"PENDING".equals(invitation.status())) {
            throw invitationUnavailable(invitationId, "群邀请已处理");
        }
        requireActiveGroup(invitation.groupId());
        requireAcceptedFriendship(invitation.inviterId(), inviteeId);
        requireActiveMemberForInvitation(invitation.groupId(), invitation.inviterId());
        List<MemberRow> existing = jdbc.query("""
                SELECT id, left_at FROM group_members WHERE group_id = ? AND user_id = ? FOR UPDATE
                """, (rs, rowNum) -> new MemberRow(rs.getLong("id"), rs.getTimestamp("left_at")),
                invitation.groupId(), inviteeId);
        if (!existing.isEmpty() && existing.getFirst().leftAt() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_MEMBER", "你已在群内");
        }
        if (existing.isEmpty()) {
            jdbc.update("INSERT INTO group_members (group_id, user_id, role) VALUES (?, ?, 'MEMBER')",
                    invitation.groupId(), inviteeId);
        } else {
            jdbc.update("UPDATE group_members SET left_at = NULL, joined_at = CURRENT_TIMESTAMP, role = 'MEMBER' WHERE id = ?",
                    existing.getFirst().id());
        }
        int updated = jdbc.update("""
                UPDATE group_invitations SET status = 'ACCEPTED', responded_at = CURRENT_TIMESTAMP
                WHERE id = ? AND invitee_id = ? AND status = 'PENDING'
                """, invitationId, inviteeId);
        if (updated == 0) {
            throw invitationUnavailable(invitationId, "群邀请已处理");
        }
        return find(invitationId, inviteeId);
    }

    @Transactional
    public InvitationResponses.Invitation reject(Long inviteeId, Long invitationId) {
        auth.me(inviteeId);
        InvitationRow invitation = findForActor(invitationId, inviteeId);
        if (!inviteeId.equals(invitation.inviteeId())) {
            throw invitationUnavailable(invitationId, "群邀请不存在、已处理或无权操作");
        }
        if ("REJECTED".equals(invitation.status())) {
            return find(invitationId, inviteeId);
        }
        if (!"PENDING".equals(invitation.status())) {
            throw invitationUnavailable(invitationId, "群邀请已处理");
        }
        int updated = jdbc.update("""
                UPDATE group_invitations SET status = 'REJECTED', responded_at = CURRENT_TIMESTAMP
                WHERE id = ? AND invitee_id = ? AND status = 'PENDING'
                """, invitationId, inviteeId);
        if (updated == 0) {
            throw invitationUnavailable(invitationId, "群邀请不存在、已处理或无权操作");
        }
        return find(invitationId, inviteeId);
    }

    @Transactional
    public InvitationResponses.Invitation cancel(Long inviterId, Long invitationId) {
        auth.me(inviterId);
        InvitationRow invitation = findForActor(invitationId, inviterId);
        if (!inviterId.equals(invitation.inviterId())) {
            throw invitationUnavailable(invitationId, "群邀请不存在、已处理或无权操作");
        }
        if ("CANCELED".equals(invitation.status())) {
            return find(invitationId, inviterId);
        }
        if (!"PENDING".equals(invitation.status())) {
            throw invitationUnavailable(invitationId, "群邀请已处理");
        }
        int updated = jdbc.update("""
                UPDATE group_invitations SET status = 'CANCELED', responded_at = CURRENT_TIMESTAMP
                WHERE id = ? AND inviter_id = ? AND status = 'PENDING'
                """, invitationId, inviterId);
        if (updated == 0) {
            throw invitationUnavailable(invitationId, "群邀请不存在、已处理或无权操作");
        }
        return find(invitationId, inviterId);
    }

    private InvitationRow findForActor(Long invitationId, Long actorId) {
        return jdbc.query("""
                SELECT id, group_id, inviter_id, invitee_id, status, created_at, responded_at
                FROM group_invitations
                WHERE id = ? AND (inviter_id = ? OR invitee_id = ?) FOR UPDATE
                """, (rs, rowNum) -> new InvitationRow(rs.getLong("id"), rs.getLong("group_id"),
                rs.getLong("inviter_id"), rs.getLong("invitee_id"), rs.getString("status"),
                rs.getTimestamp("created_at"), rs.getTimestamp("responded_at")), invitationId, actorId, actorId)
                .stream().findFirst().orElseThrow(() -> invitationUnavailable(invitationId, "群邀请不存在、已处理或无权操作"));
    }

    private InvitationResponses.Invitation find(Long invitationId, Long actorId) {
        return jdbc.query("""
                SELECT id, group_id, inviter_id, invitee_id, status, created_at, responded_at
                FROM group_invitations WHERE id = ? AND (inviter_id = ? OR invitee_id = ?)
                """, this::map, invitationId, actorId, actorId).stream().findFirst()
                .orElseThrow(() -> invitationUnavailable(invitationId, "群邀请不存在"));
    }

    private InvitationResponses.Invitation map(ResultSet rs, int rowNum) throws SQLException {
        return new InvitationResponses.Invitation(rs.getLong("id"), rs.getLong("group_id"),
                rs.getLong("inviter_id"), rs.getLong("invitee_id"), rs.getString("status"),
                instant(rs.getTimestamp("created_at")), instant(rs.getTimestamp("responded_at")));
    }

    private void requireAcceptedFriendship(Long first, Long second) {
        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM friends
                WHERE LEAST(requester_id, addressee_id) = LEAST(?, ?)
                  AND GREATEST(requester_id, addressee_id) = GREATEST(?, ?)
                  AND status = 'ACCEPTED'
                """, Integer.class, first, second, first, second);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_FRIENDS", "只有已接受好友才能互相邀请入群");
        }
    }

    private void requireActiveMember(Long groupId, Long userId, String message) {
        if (!isActiveMember(groupId, userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
        }
    }

    private void requireActiveMemberForInvitation(Long groupId, Long inviterId) {
        List<Long> activeMemberIds = jdbc.query("""
                SELECT id FROM group_members
                WHERE group_id = ? AND user_id = ? AND left_at IS NULL
                FOR UPDATE
                """, (rs, rowNum) -> rs.getLong("id"), groupId, inviterId);
        if (activeMemberIds.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "INVITER_NOT_MEMBER", "邀请人已离开该群，邀请不可再接受");
        }
    }

    private boolean isActiveMember(Long groupId, Long userId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM group_members WHERE group_id = ? AND user_id = ? AND left_at IS NULL",
                Integer.class, groupId, userId);
        return count != null && count > 0;
    }

    private void requireActiveGroup(Long groupId) {
        String status = jdbc.query("SELECT status FROM travel_groups WHERE id = ?", (rs, rowNum) -> rs.getString("status"), groupId)
                .stream().findFirst().orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "GROUP_NOT_FOUND", "群组不存在"));
        if (!"ACTIVE".equals(status)) {
            throw new ApiException(HttpStatus.CONFLICT, "GROUP_DISSOLVED", "已解散的活动不能创建新邀请");
        }
    }

    private void requireActiveUser(Long userId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ? AND status = 'ACTIVE'", Integer.class, userId);
        if (count == null || count == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "目标用户不存在");
        }
    }

    private ApiException invitationUnavailable(Long id, String message) {
        return new ApiException(HttpStatus.CONFLICT, "INVITATION_UNAVAILABLE", message);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    record InvitationRow(Long id, Long groupId, Long inviterId, Long inviteeId, String status,
                         Timestamp createdAt, Timestamp respondedAt) {
    }

    private record MemberRow(Long id, Timestamp leftAt) {
    }
}
