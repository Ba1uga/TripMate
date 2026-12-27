package com.tripmate.auth;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tripmate.common.ApiException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;

class VerificationCodeServiceTest {
    @TempDir Path directory;

    @Test
    void localMailboxWritesRandomJsonAndCodesAreSingleUse() throws Exception {
        VerificationCodeService service = new VerificationCodeService(directory.toString());
        service.send("person@example.com", "signup");
        Path file;
        try (var files = Files.list(directory)) { file = files.findFirst().orElseThrow(); }
        String json = Files.readString(file);
        String code = json.replaceAll("(?s).*\\\"code\\\":\\\"(\\d{6})\\\".*", "$1");
        assertTrue(code.matches("\\d{6}"));
        service.verify("person@example.com", "signup", code);
        assertThrows(ApiException.class, () -> service.verify("person@example.com", "signup", code));
    }

    @Test
    void missingTransportFailsExplicitly() {
        ApiException error = assertThrows(ApiException.class,
                () -> new VerificationCodeService("").send("person@example.com", "login"));
        assertTrue(error.status() == HttpStatus.SERVICE_UNAVAILABLE);
    }
}
