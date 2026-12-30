package com.tripmate.auth;

import com.tripmate.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Stream;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@Service
public class VerificationCodeService {
    private final Map<String, Entry> codes = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final String codeDir;
    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String mailFrom;
    public VerificationCodeService(String codeDir) {
        this(codeDir, new ObjectProvider<JavaMailSender>() {
            public JavaMailSender getObject(Object... args) { return null; }
            public JavaMailSender getIfAvailable() { return null; }
            public JavaMailSender getIfUnique() { return null; }
            public JavaMailSender getObject() { return null; }
        }, false, "");
    }
    @Autowired
    public VerificationCodeService(@Value("${tripmate.code-dir:}") String codeDir,
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${tripmate.mail.enabled:false}") boolean mailEnabled,
            @Value("${tripmate.mail.from:}") String mailFrom) {
        this.codeDir = codeDir; this.mailSender = mailSender == null ? null : mailSender.getIfAvailable(); this.mailEnabled = mailEnabled; this.mailFrom = mailFrom;
    }
    public void send(String username, String purpose) {
        username = username == null ? "" : username.trim().toLowerCase();
        if (!username.matches("^[a-z0-9._%+\\-]{1,64}@[a-z0-9.\\-]{1,190}\\.[a-z]{2,}$"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EMAIL", "当前仅支持邮箱验证码");
        if (!purpose.equals("login") && !purpose.equals("signup") && !purpose.equals("reset"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PURPOSE", "验证码用途无效");
        String key = username + ":" + purpose;
        Entry old = codes.get(key);
        if (old != null && Instant.now().isBefore(old.sentAt.plusSeconds(60)))
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "CODE_COOLDOWN", "请稍后再试");
        String code = String.format("%06d", random.nextInt(1_000_000));
        codes.put(key, new Entry(code, Instant.now(), 0));
        if (mailEnabled && mailSender != null) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                if (mailFrom != null && !mailFrom.isBlank()) message.setFrom(mailFrom);
                message.setTo(username);
                message.setSubject("TripMate 验证码");
                message.setText("你的 TripMate 验证码是 " + code + "，5 分钟内有效。请勿将验证码告知他人。");
                mailSender.send(message);
                return;
            } catch (Exception e) { codes.remove(key); throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CODE_CHANNEL_UNAVAILABLE", "邮件发送失败，请稍后重试"); }
        } else if (mailEnabled) {
            codes.remove(key);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CODE_CHANNEL_UNAVAILABLE", "邮件服务未配置");
        }
        if (codeDir == null || codeDir.isBlank()) {
            codes.remove(key);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CODE_CHANNEL_UNAVAILABLE", "验证码发送服务未配置");
        }
        try {
            Path dir = Path.of(codeDir); Files.createDirectories(dir);
            Files.writeString(dir.resolve(java.util.UUID.randomUUID()+".json"),
                    "{\"username\":\""+json(username)+"\",\"purpose\":\""+json(purpose)+"\",\"code\":\""+code+"\"}", StandardCharsets.UTF_8);
        } catch (Exception e) { codes.remove(key); throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "CODE_CHANNEL_UNAVAILABLE", "验证码发送服务不可用"); }
    }
    private String json(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }
    public void verify(String username, String purpose, String code) {
        String normalizedUsername = username.trim().toLowerCase();
        String key = normalizedUsername+":"+purpose;
        Entry e = codes.get(key);
        if (e == null) {
            e = loadPersistedCode(normalizedUsername, purpose);
            if (e != null) {
                Entry existing = codes.putIfAbsent(key, e);
                if (existing != null) e = existing;
            }
        }
        if (e == null || !Instant.now().isBefore(e.sentAt.plusSeconds(300)) || e.attempts >= 5 || !e.code.equals(code)) {
            if (e != null && e.attempts < 5) {
                Entry updated = codes.computeIfPresent(key,
                        (k, current) -> new Entry(current.code, current.sentAt, current.attempts + 1));
                if (updated != null && updated.attempts >= 5) removePersistedCode(normalizedUsername, purpose, updated.code);
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CODE", "验证码错误或已过期");
        }
        codes.remove(key, e);
        removePersistedCode(normalizedUsername, purpose, e.code);
    }

    private void removePersistedCode(String username, String purpose, String code) {
        if (codeDir == null || codeDir.isBlank()) return;
        try (Stream<Path> files = Files.list(Path.of(codeDir))) {
            files.filter(path -> path.getFileName().toString().endsWith(".json"))
                    .filter(path -> {
                        PersistedCode persisted = readCodeFile(path);
                        return persisted != null && persisted.username().equals(username)
                                && persisted.purpose().equals(purpose) && persisted.code().equals(code);
                    })
                    .forEach(path -> {
                        try { Files.deleteIfExists(path); } catch (Exception ignored) {}
                    });
        } catch (Exception ignored) {
        }
    }

    private Entry loadPersistedCode(String username, String purpose) {
        if (codeDir == null || codeDir.isBlank()) return null;
        try (Stream<Path> files = Files.list(Path.of(codeDir))) {
            return files.filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted((left, right) -> {
                        try {
                            return Files.getLastModifiedTime(right).compareTo(Files.getLastModifiedTime(left));
                        } catch (Exception ignored) {
                            return 0;
                        }
                    })
                    .map(this::readCodeFile)
                    .filter(entry -> entry != null && entry.username().equals(username)
                            && entry.purpose().equals(purpose))
                    .findFirst()
                    .map(entry -> new Entry(entry.code(), entry.sentAt(), entry.attempts()))
                    .orElse(null);
        } catch (Exception ignored) {
            return null;
        }
    }

    private PersistedCode readCodeFile(Path path) {
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            String username = value(json, "username");
            String purpose = value(json, "purpose");
            String code = value(json, "code");
            if (username == null || purpose == null || code == null) return null;
            return new PersistedCode(username.toLowerCase(), purpose, code,
                    Files.getLastModifiedTime(path).toInstant(), 0);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String value(String json, String key) {
        String marker = "\"" + key + "\":\"";
        int start = json.indexOf(marker);
        if (start < 0) return null;
        start += marker.length();
        int end = json.indexOf('"', start);
        return end < 0 ? null : json.substring(start, end);
    }
    public String createResetToken(String username) {
        String token = java.util.UUID.randomUUID().toString();
        codes.put(username.trim().toLowerCase()+":reset-token", new Entry(token, Instant.now(), 0));
        return token;
    }
    public void verifyResetToken(String username, String token) {
        Entry e = codes.get(username.trim().toLowerCase()+":reset-token");
        String key = username.trim().toLowerCase()+":reset-token";
        if (e == null || !Instant.now().isBefore(e.sentAt.plusSeconds(300)) || !e.code.equals(token)
                || !codes.remove(key, e))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", "重置凭据错误或已过期");
    }
    private record Entry(String code, Instant sentAt, int attempts) {}
    private record PersistedCode(String username, String purpose, String code, Instant sentAt, int attempts) {}
}
