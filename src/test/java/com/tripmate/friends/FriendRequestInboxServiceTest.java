package com.tripmate.friends;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmate.auth.AuthService;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class FriendRequestInboxServiceTest {
    @SuppressWarnings("unchecked")
    @Test
    void creatingPendingRequestCreatesRecipientNotification() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        FriendService service = new FriendService(jdbc, auth);
        ResultSet row = outgoingRelationshipRow();
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            RowMapper<?> mapper = invocation.getArgument(1);
            if (sql.contains("INSERT INTO friends")) {
                ResultSet inserted = mock(ResultSet.class);
                when(inserted.getLong("id")).thenReturn(19L);
                return List.of(mapper.mapRow(inserted, 0));
            }
            return List.of(mapper.mapRow(row, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        FriendResponses.Relationship result = service.create(7L, new FriendRequests.Create(9L));

        assertEquals("PENDING", result.status());
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("INSERT INTO notifications"), any(Object[].class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void handlingPendingRequestUpdatesRelationshipAndNotification() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        FriendService service = new FriendService(jdbc, auth);
        ResultSet row = relationshipRow("ACCEPTED");
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            RowMapper<?> mapper = invocation.getArgument(1);
            if (sql.contains("FOR UPDATE")) {
                ResultSet locked = mock(ResultSet.class);
                when(locked.getString("status")).thenReturn("PENDING");
                return List.of(mapper.mapRow(locked, 0));
            }
            return List.of(mapper.mapRow(row, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        FriendResponses.Relationship result = service.accept(9L, 19L);

        assertEquals("ACCEPTED", result.status());
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("UPDATE friends"), any(Object[].class));
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("UPDATE notifications"), any(Object[].class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void repeatingSameDecisionKeepsStableResultAndRefreshesNotificationState() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        FriendService service = new FriendService(jdbc, auth);
        ResultSet row = relationshipRow("REJECTED");
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            RowMapper<?> mapper = invocation.getArgument(1);
            if (sql.contains("FOR UPDATE")) {
                ResultSet locked = mock(ResultSet.class);
                when(locked.getString("status")).thenReturn("REJECTED");
                return List.of(mapper.mapRow(locked, 0));
            }
            return List.of(mapper.mapRow(row, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        FriendResponses.Relationship result = service.reject(9L, 19L);

        assertEquals("REJECTED", result.status());
        verify(jdbc, never()).update(org.mockito.ArgumentMatchers.contains("UPDATE friends"), any(Object[].class));
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("UPDATE notifications"), any(Object[].class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void inboxListFiltersWithoutWritingAndCountsReadAndHandledSeparately() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        FriendRequestInboxService service = new FriendRequestInboxService(jdbc, auth);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(7L))).thenReturn(List.of());
        when(jdbc.queryForObject(anyString(), any(RowMapper.class), eq(7L)))
                .thenReturn(new FriendResponses.NotificationCounts(2, 1));

        assertEquals(List.of(), service.list(7L, "UNREAD", "PENDING"));
        FriendResponses.NotificationCounts counts = service.counts(7L);

        assertEquals(2, counts.unread());
        assertEquals(1, counts.unhandled());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
        verify(jdbc).query(org.mockito.ArgumentMatchers.contains("n.read_at IS NULL"), any(RowMapper.class), eq(7L));
        verify(jdbc).query(org.mockito.ArgumentMatchers.contains("n.handled_at IS NULL"), any(RowMapper.class), eq(7L));
    }

    @SuppressWarnings("unchecked")
    @Test
    void markingReadIsExplicitAndScopedToRecipient() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        FriendRequestInboxService service = new FriendRequestInboxService(jdbc, auth);
        ResultSet row = notificationRow();
        doAnswer(invocation -> List.of(((RowMapper<Object>) invocation.getArgument(1)).mapRow(row, 0)))
                .when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        FriendResponses.InboxItem result = service.markRead(7L, 31L);

        assertEquals("FRIEND_REQUEST", result.type());
        assertEquals(Instant.parse("2027-01-02T08:01:00Z"), result.readAt());
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("WHERE id = ? AND recipient_id = ?"), any(Object[].class));
    }

    private ResultSet relationshipRow(String status) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getLong("id")).thenReturn(19L);
        when(row.getLong("user_id")).thenReturn(7L);
        when(row.getLong("requester_id")).thenReturn(7L);
        when(row.getLong("addressee_id")).thenReturn(9L);
        when(row.getString("status")).thenReturn(status);
        when(row.getString("username")).thenReturn("alice");
        when(row.getString("nickname")).thenReturn("Alice");
        when(row.getString("avatar_url")).thenReturn(null);
        when(row.getBoolean("online")).thenReturn(false);
        when(row.getString("remark")).thenReturn("");
        when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(Instant.parse("2027-01-02T08:00:00Z")));
        when(row.getTimestamp("responded_at")).thenReturn(Timestamp.from(Instant.parse("2027-01-02T08:01:00Z")));
        return row;
    }

    private ResultSet outgoingRelationshipRow() throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getLong("id")).thenReturn(19L);
        when(row.getLong("user_id")).thenReturn(9L);
        when(row.getLong("requester_id")).thenReturn(7L);
        when(row.getLong("addressee_id")).thenReturn(9L);
        when(row.getString("status")).thenReturn("PENDING");
        when(row.getString("username")).thenReturn("bob");
        when(row.getString("nickname")).thenReturn("Bob");
        when(row.getBoolean("online")).thenReturn(false);
        when(row.getString("remark")).thenReturn("");
        when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(Instant.parse("2027-01-02T08:00:00Z")));
        when(row.getTimestamp("responded_at")).thenReturn(null);
        return row;
    }

    private ResultSet notificationRow() throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getLong("notification_id")).thenReturn(31L);
        when(row.getString("type")).thenReturn("FRIEND_REQUEST");
        when(row.getLong("friend_request_id")).thenReturn(19L);
        when(row.getLong("actor_id")).thenReturn(9L);
        when(row.getString("username")).thenReturn("bob");
        when(row.getString("nickname")).thenReturn("Bob");
        when(row.getString("request_status")).thenReturn("PENDING");
        when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(Instant.parse("2027-01-02T08:00:00Z")));
        when(row.getTimestamp("read_at")).thenReturn(Timestamp.from(Instant.parse("2027-01-02T08:01:00Z")));
        when(row.getTimestamp("handled_at")).thenReturn(null);
        return row;
    }
}
