package com.tripmate.auth;

import com.tripmate.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class VerificationCodeService {
    private final Map<String, Entry> codes = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final String codeDir;
    public VerificationCodeService(@Value("${tripmate.code-dir:}") String codeDir) { this.codeDir = codeDir; }
    public void send(String username, String purpose) {
        if (!purpose.equals("login") && !purpose.equals("signup") && !purpose.equals("reset"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PURPOSE", "验证码用途无效");
        String key = username.trim().toLowerCase() + ":" + purpose;
        Entry old = codes.get(key);
        if (old != null && Instant.now().isBefore(old.sentAt.plusSeconds(60)))
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "CODE_COOLDOWN", "请稍后再试");
        String code = String.format("%06d", random.nextInt(1_000_000));
        codes.put(key, new Entry(code, Instant.now()));
        if (codeDir == null || codeDir.isBlank()) {
            codes.remove(key);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CODE_CHANNEL_UNAVAILABLE", "验证码发送服务未配置");
        }
        try {
            Path dir = Path.of(codeDir); Files.createDirectories(dir);
            Files.writeString(dir.resolve(java.util.UUID.randomUUID()+".json"),
                    "{\"username\":\""+username+"\",\"purpose\":\""+purpose+"\",\"code\":\""+code+"\"}", StandardCharsets.UTF_8);
        } catch (Exception e) { codes.remove(key); throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CODE_CHANNEL_UNAVAILABLE", "验证码发送服务不可用"); }
    }
    public void verify(String username, String purpose, String code) {
        Entry e = codes.get(username.trim().toLowerCase()+":"+purpose);
        if (e == null || !Instant.now().isBefore(e.sentAt.plusSeconds(300)) || !e.code.equals(code))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CODE", "验证码错误或已过期");
        codes.remove(username.trim().toLowerCase()+":"+purpose, e);
    }
    public String createResetToken(String username) {
        String token = java.util.UUID.randomUUID().toString();
        codes.put(username.trim().toLowerCase()+":reset-token", new Entry(token, Instant.now()));
        return token;
    }
    public void verifyResetToken(String username, String token) {
        Entry e = codes.get(username.trim().toLowerCase()+":reset-token");
        String key = username.trim().toLowerCase()+":reset-token";
        if (e == null || !Instant.now().isBefore(e.sentAt.plusSeconds(300)) || !e.code.equals(token)
                || !codes.remove(key, e))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", "重置凭据错误或已过期");
    }
    private record Entry(String code, Instant sentAt) {}
}
