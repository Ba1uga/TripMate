package com.tripmate.auth;

import com.tripmate.common.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.time.Instant;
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
        validateContact(username);
        validatePassword(request.password());
        if (!request.agree()) throw new ApiException(HttpStatus.BAD_REQUEST, "AGREEMENT_REQUIRED", "请先同意服务条款和隐私政策");
        if (nickname.length() < 2 || nickname.length() > 24) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_NICKNAME", "昵称长度须为2至24个字符");
        if (jdbc.query("SELECT id FROM users WHERE lower(username) = lower(?)", this::singleId, username) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "用户名已存在");
        }
        try {
            Long id = jdbc.queryForObject(
                    "INSERT INTO users (username, password_hash, nickname, avatar_url, verified_at) VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP) RETURNING id",
                    Long.class, username, hasher.hash(request.password()), nickname, request.avatarUrl());
            return authenticated(id);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "用户名已存在");
        }
    }

    public AuthResponses.Authenticated loginByCode(String username) {
        return loginByCode(username, false);
    }

    public AuthResponses.Authenticated loginByCode(String username, boolean keepSession) {
        UserRow user = findUser(username);
        if (user == null || user.verifiedAt() == null)
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "账号或验证码错误");
        if (!"ACTIVE".equals(user.status())) throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "账号已停用");
        return new AuthResponses.Authenticated(sessions.create(user.id(), keepSession), "TEMPORARY_MEMORY", user.view());
    }

    public boolean isVerifiedContact(String username) {
        UserRow user = findUser(username);
        return user != null && user.verifiedAt() != null;
    }

    @Transactional
    public void resetPassword(String username, String password) {
        validatePassword(password);
        UserRow user = findUser(username);
        if (user == null || user.verifiedAt() == null)
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", "账号未验证");
        jdbc.update("UPDATE users SET password_hash = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", hasher.hash(password), user.id());
        sessions.revokeAllForUser(user.id());
    }

    private void validateContact(String username) {
        boolean phone = username.matches("^\\+?[1-9]\\d{7,14}$");
        boolean email = username.matches("^[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]{1,190}\\.[A-Za-z]{2,}$");
        if (!phone && !email) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CONTACT", "请输入有效手机号或邮箱");
    }

    private void validatePassword(String password) {
        if (password.length() < 8 || password.length() > 64 || !password.matches("(?s).*[A-Za-z].*") || !password.matches("(?s).*\\d.*"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "密码需为8至64位且包含字母和数字");
    }

    public AuthResponses.Authenticated login(AuthRequests.Login request) {
        UserRow user = jdbc.query("SELECT " + USER_COLUMNS + ", password_hash, verified_at FROM users WHERE lower(username) = lower(?)",
                this::mapUser, request.username().trim()).stream().findFirst().orElse(null);
        if (user == null || !hasher.matches(request.password(), user.passwordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "用户名或密码错误");
        }
        if (!"ACTIVE".equals(user.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", "账号已停用");
        }
        return new AuthResponses.Authenticated(sessions.create(user.id(), request.keepSession()), "TEMPORARY_MEMORY", user.view());
    }

    public UserView me(Long userId) {
        UserRow user = jdbc.query("SELECT " + USER_COLUMNS + ", password_hash, verified_at FROM users WHERE id = ?",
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
                rs.getString("avatar_url"), rs.getString("status"), rs.getString("password_hash"), rs.getTimestamp("verified_at") == null ? null : rs.getTimestamp("verified_at").toInstant());
    }

    private UserRow findUser(String username) {
        return jdbc.query("SELECT " + USER_COLUMNS + ", password_hash, verified_at FROM users WHERE lower(username) = lower(?)",
                this::mapUser, username.trim()).stream().findFirst().orElse(null);
    }

    private record UserRow(Long id, String username, String nickname, String avatarUrl, String status,
                           String passwordHash, Instant verifiedAt) {
        UserView view() {
            return new UserView(id, username, nickname, avatarUrl, status);
        }
    }
}
