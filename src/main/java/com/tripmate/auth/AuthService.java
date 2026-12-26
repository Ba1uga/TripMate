package com.tripmate.auth;

import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final String USER_COLUMNS = "id, username, nickname, avatar_url, status";
    private final JdbcTemplate jdbc;
    private final PasswordHasher hasher;
    private final AuthSessionService sessions;

    public AuthService(JdbcTemplate jdbc, PasswordHasher hasher, AuthSessionService sessions) {
        this.jdbc = jdbc;
        this.hasher = hasher;
        this.sessions = sessions;
    }

    @Transactional
    public AuthResponses.Authenticated register(AuthRequests.Register request) {
        String username = request.username().trim();
        String nickname = request.nickname().trim();
        if (jdbc.query("SELECT id FROM users WHERE lower(username) = lower(?)", this::singleId, username) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "用户名已存在");
        }
        try {
            Long id = jdbc.queryForObject(
                    "INSERT INTO users (username, password_hash, nickname, avatar_url) VALUES (?, ?, ?, ?) RETURNING id",
                    Long.class, username, hasher.hash(request.password()), nickname, request.avatarUrl());
            return authenticated(id);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "用户名已存在");
        }
    }

    public AuthResponses.Authenticated login(AuthRequests.Login request) {
        UserRow user = jdbc.query("SELECT " + USER_COLUMNS + ", password_hash FROM users WHERE lower(username) = lower(?)",
                this::mapUser, request.username().trim()).stream().findFirst().orElse(null);
        if (user == null || !hasher.matches(request.password(), user.passwordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "用户名或密码错误");
        }
        if (!"ACTIVE".equals(user.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "账号已停用");
        }
        return new AuthResponses.Authenticated(sessions.create(user.id()), "TEMPORARY_MEMORY", user.view());
    }

    public UserView me(Long userId) {
        UserRow user = jdbc.query("SELECT " + USER_COLUMNS + ", password_hash FROM users WHERE id = ?",
                this::mapUser, userId).stream().findFirst().orElse(null);
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "账号不存在");
        }
        if (!"ACTIVE".equals(user.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "账号已停用");
        }
        return user.view();
    }

    private AuthResponses.Authenticated authenticated(Long id) {
        return new AuthResponses.Authenticated(sessions.create(id), "TEMPORARY_MEMORY", me(id));
    }

    private Long singleId(ResultSet rs) throws SQLException {
        return rs.next() ? rs.getLong("id") : null;
    }

    private UserRow mapUser(ResultSet rs, int rowNum) throws SQLException {
        return new UserRow(rs.getLong("id"), rs.getString("username"), rs.getString("nickname"),
                rs.getString("avatar_url"), rs.getString("status"), rs.getString("password_hash"));
    }

    private record UserRow(Long id, String username, String nickname, String avatarUrl, String status,
                           String passwordHash) {
        UserView view() {
            return new UserView(id, username, nickname, avatarUrl, status);
        }
    }
}
