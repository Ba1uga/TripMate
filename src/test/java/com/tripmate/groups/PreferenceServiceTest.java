package com.tripmate.groups;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.tripmate.auth.AuthService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class PreferenceServiceTest {
    @Mock private JdbcTemplate jdbc;
    @Mock private AuthService auth;

    @Test
    void missingPreferenceReturnsPrivateEmptyViewForCurrentMember() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(11L), eq(7L))).thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), eq(11L), eq(7L))).thenReturn(List.of());

        PreferenceResponses.Detail detail = new PreferenceService(jdbc, auth, new ObjectMapper()).get(7L, 11L);

        assertEquals(7L, detail.userId());
        assertEquals(11L, detail.groupId());
        assertEquals("ANY", detail.indoorOutdoor());
        assertEquals(List.of(), detail.cannotEat());
    }
}
