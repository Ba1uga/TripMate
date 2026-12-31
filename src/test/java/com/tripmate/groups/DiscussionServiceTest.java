package com.tripmate.groups;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

import com.tripmate.auth.AuthService;
import com.tripmate.common.ApiException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class DiscussionServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private AuthService auth;

    @Test
    void nonMemberCannotReadDiscussion() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(0);

        ApiException error = assertThrows(ApiException.class,
                () -> new DiscussionService(jdbc, auth).messages(7L, 11L, 0, 50));

        assertEquals(HttpStatus.NOT_FOUND, error.status());
        assertEquals("NOT_FOUND", error.code());
        verify(jdbc, org.mockito.Mockito.never()).query(anyString(), any(RowMapper.class), eq(11L),
                eq(50), eq(0));
    }

    @Test
    void dissolvedGroupRejectsMessageBeforeInsert() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(11L))).thenReturn(List.of("DISSOLVED"));

        ApiException error = assertThrows(ApiException.class,
                () -> new DiscussionService(jdbc, auth).send(7L, 11L,
                        new DiscussionRequests.Send("retry-key", "hello")));

        assertEquals(HttpStatus.CONFLICT, error.status());
        assertEquals("GROUP_DISSOLVED", error.code());
        verify(jdbc, org.mockito.Mockito.never()).queryForObject(
                org.mockito.ArgumentMatchers.contains("INSERT INTO discussion_messages"),
                eq(Long.class), eq(11L), eq(7L), eq("retry-key"), eq("hello"));
    }

    @Test
    void nonMemberCannotSendDiscussionMessage() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(0);

        ApiException error = assertThrows(ApiException.class,
                () -> new DiscussionService(jdbc, auth).send(7L, 11L,
                        new DiscussionRequests.Send("retry-key", "hello")));

        assertEquals(HttpStatus.FORBIDDEN, error.status());
        assertEquals("FORBIDDEN", error.code());
        verify(jdbc, org.mockito.Mockito.never()).query(anyString(), any(RowMapper.class), eq(11L));
        verify(jdbc, org.mockito.Mockito.never()).queryForObject(
                org.mockito.ArgumentMatchers.contains("INSERT INTO discussion_messages"),
                eq(Long.class), eq(11L), eq(7L), eq("retry-key"), eq("hello"));
    }

    @Test
    void activeMemberSendsMessageWithClientIdempotencyKey() {
        Instant createdAt = Instant.parse("2026-12-31T12:00:00Z");
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(11L))).thenReturn(List.of("ACTIVE"));
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("INSERT INTO discussion_messages"),
                eq(Long.class), eq(11L), eq(7L), eq("retry-key"), eq("hello"))).thenReturn(41L);
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("SELECT id,group_id,sender_id,content"),
                any(RowMapper.class), eq(41L))).thenReturn(new DiscussionResponses.Message(
                        41L, 11L, 7L, "hello", "retry-key", createdAt));

        DiscussionResponses.Message result = new DiscussionService(jdbc, auth).send(7L, 11L,
                new DiscussionRequests.Send("retry-key", " hello "));

        assertEquals("retry-key", result.clientMessageId());
        assertEquals("hello", result.content());
        verify(jdbc).queryForObject(org.mockito.ArgumentMatchers.contains("INSERT INTO discussion_messages"),
                eq(Long.class), eq(11L), eq(7L), eq("retry-key"), eq("hello"));
    }

    @Test
    void duplicateClientMessageIdReturnsSameLogicalMessage() {
        Instant createdAt = Instant.parse("2026-12-31T12:00:00Z");
        DiscussionResponses.Message stored = new DiscussionResponses.Message(
                41L, 11L, 7L, "hello", "retry-key", createdAt);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(11L))).thenReturn(List.of("ACTIVE"));
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("INSERT INTO discussion_messages"),
                eq(Long.class), eq(11L), eq(7L), eq("retry-key"), eq("hello"))).thenReturn(41L);
        when(jdbc.queryForObject(org.mockito.ArgumentMatchers.contains("SELECT id,group_id,sender_id,content"),
                any(RowMapper.class), eq(41L))).thenReturn(stored);

        DiscussionService service = new DiscussionService(jdbc, auth);
        DiscussionResponses.Message first = service.send(7L, 11L,
                new DiscussionRequests.Send("retry-key", "hello"));
        DiscussionResponses.Message retry = service.send(7L, 11L,
                new DiscussionRequests.Send("retry-key", "hello"));

        assertEquals(first, retry);
        verify(jdbc, times(2)).queryForObject(
                org.mockito.ArgumentMatchers.contains("INSERT INTO discussion_messages"),
                eq(Long.class), eq(11L), eq(7L), eq("retry-key"), eq("hello"));
        verify(jdbc, times(2)).queryForObject(
                org.mockito.ArgumentMatchers.contains("SELECT id,group_id,sender_id,content"),
                any(RowMapper.class), eq(41L));
    }
}
