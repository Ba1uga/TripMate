package com.tripmate.friends;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

class InvitationServiceTest {
    @SuppressWarnings("unchecked")
    @Test
    void createRejectsDissolvedGroupBeforeCheckingInviter() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        InvitationService service = new InvitationService(jdbc, auth);
        doAnswer(invocation -> {
            RowMapper<?> mapper = invocation.getArgument(1);
            ResultSet row = mock(ResultSet.class);
            when(row.getString("status")).thenReturn("DISSOLVED");
            return List.of(mapper.mapRow(row, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));

        ApiException error = assertThrows(ApiException.class,
                () -> service.create(7L, 11L, new InvitationRequests.Create(9L)));

        assertEquals("GROUP_DISSOLVED", error.code());
        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void createUsesPendingUpsertAndReturnsExistingInvitationId() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        InvitationService service = new InvitationService(jdbc, auth);
        ResultSet row = mock(ResultSet.class);
        when(row.getLong("id")).thenReturn(42L);
        when(row.getLong("group_id")).thenReturn(11L);
        when(row.getLong("inviter_id")).thenReturn(7L);
        when(row.getLong("invitee_id")).thenReturn(9L);
        when(row.getString("status")).thenReturn("PENDING");
        when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(Instant.parse("2026-12-26T06:00:00Z")));
        when(row.getTimestamp("responded_at")).thenReturn(null);
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            RowMapper<?> mapper = invocation.getArgument(1);
            if (sql.contains("FROM travel_groups")) {
                ResultSet group = mock(ResultSet.class);
                when(group.getString("status")).thenReturn("ACTIVE");
                return List.of(mapper.mapRow(group, 0));
            }
            return List.of(mapper.mapRow(row, 0));
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1, 1, 1, 0);
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("INSERT INTO group_invitations"),
                eq(Long.class), any(Object[].class))).thenReturn(42L);

        InvitationResponses.Invitation result = service.create(7L, 11L, new InvitationRequests.Create(9L));

        assertEquals(42L, result.id());
        verify(jdbc).queryForObject(
                org.mockito.ArgumentMatchers.contains("ON CONFLICT (group_id, invitee_id) WHERE status = 'PENDING'"),
                eq(Long.class), any(Object[].class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void acceptRejectsInvitationWhenInviterHasLeftGroup() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        InvitationService service = new InvitationService(jdbc, auth);
        ResultSet row = mock(ResultSet.class);
        when(row.getLong("id")).thenReturn(23L);
        when(row.getLong("group_id")).thenReturn(11L);
        when(row.getLong("inviter_id")).thenReturn(7L);
        when(row.getLong("invitee_id")).thenReturn(9L);
        when(row.getString("status")).thenReturn("PENDING");
        when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(Instant.parse("2026-12-26T06:00:00Z")));
        when(row.getTimestamp("responded_at")).thenReturn(null);
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            RowMapper<InvitationService.InvitationRow> mapper = invocation.getArgument(1);
            if (sql.contains("FROM group_invitations")) {
                return List.of(mapper.mapRow(row, 0));
            }
            if (sql.contains("FROM travel_groups")) {
                return List.of("ACTIVE");
            }
            return List.of();
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1);

        ApiException error = assertThrows(ApiException.class, () -> service.accept(9L, 23L));

        assertEquals("INVITER_NOT_MEMBER", error.code());
        verify(jdbc, never()).update(org.mockito.ArgumentMatchers.contains("INSERT INTO group_members"),
                org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void acceptingAlreadyAcceptedInvitationReturnsStableResultWithoutWriting() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        InvitationService service = new InvitationService(jdbc, auth);
        ResultSet row = mock(ResultSet.class);
        when(row.getLong("id")).thenReturn(23L);
        when(row.getLong("group_id")).thenReturn(11L);
        when(row.getLong("inviter_id")).thenReturn(7L);
        when(row.getLong("invitee_id")).thenReturn(9L);
        when(row.getString("status")).thenReturn("ACCEPTED");
        when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(Instant.parse("2026-12-26T06:00:00Z")));
        when(row.getTimestamp("responded_at")).thenReturn(Timestamp.from(Instant.parse("2026-12-26T06:01:00Z")));
        doAnswer(invocation -> {
            RowMapper<?> mapper = invocation.getArgument(1);
            Object mapped = mapper.mapRow(row, 0);
            return List.of(mapped);
        }).when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));

        InvitationResponses.Invitation result = service.accept(9L, 23L);

        assertEquals("ACCEPTED", result.status());
        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void rejectingAlreadyRejectedInvitationReturnsStableResultWithoutWriting() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        InvitationService service = new InvitationService(jdbc, auth);
        ResultSet row = invitationRow("REJECTED");
        doAnswer(invocation -> List.of(((RowMapper<Object>) invocation.getArgument(1)).mapRow(row, 0)))
                .when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));

        InvitationResponses.Invitation result = service.reject(9L, 23L);

        assertEquals("REJECTED", result.status());
        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void cancelingAlreadyCanceledInvitationReturnsStableResultWithoutWriting() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthService auth = mock(AuthService.class);
        InvitationService service = new InvitationService(jdbc, auth);
        ResultSet row = invitationRow("CANCELED");
        doAnswer(invocation -> List.of(((RowMapper<Object>) invocation.getArgument(1)).mapRow(row, 0)))
                .when(jdbc).query(anyString(), any(RowMapper.class), any(Object[].class));

        InvitationResponses.Invitation result = service.cancel(7L, 23L);

        assertEquals("CANCELED", result.status());
        verify(jdbc, never()).update(anyString(), org.mockito.ArgumentMatchers.<Object[]>any());
    }

    private ResultSet invitationRow(String status) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getLong("id")).thenReturn(23L);
        when(row.getLong("group_id")).thenReturn(11L);
        when(row.getLong("inviter_id")).thenReturn(7L);
        when(row.getLong("invitee_id")).thenReturn(9L);
        when(row.getString("status")).thenReturn(status);
        when(row.getTimestamp("created_at")).thenReturn(Timestamp.from(Instant.parse("2026-12-26T06:00:00Z")));
        when(row.getTimestamp("responded_at")).thenReturn(Timestamp.from(Instant.parse("2026-12-26T06:01:00Z")));
        return row;
    }
}
