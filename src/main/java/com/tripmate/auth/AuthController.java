package com.tripmate.auth;

import com.tripmate.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Autowired;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    private final AuthService auth;
    private final AuthSessionService sessions;
    private final VerificationCodeService codes;

    public AuthController(AuthService auth, AuthSessionService sessions) {
        this(auth, sessions, new VerificationCodeService(""));
    }

    @Autowired
    public AuthController(AuthService auth, AuthSessionService sessions, VerificationCodeService codes) {
        this.auth = auth;
        this.sessions = sessions;
        this.codes = codes;
    }

    @PostMapping("/auth/register")
    public ApiResponse<AuthResponses.Authenticated> register(@Valid @RequestBody AuthRequests.Register request) {
        if (!request.agree()) throw new com.tripmate.common.ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "AGREEMENT_REQUIRED", "请先同意服务条款和隐私政策");
        codes.verify(request.username(), "signup", request.code());
        return ApiResponse.ok(auth.register(request));
    }

    @PostMapping("/auth/login")
    public ApiResponse<AuthResponses.Authenticated> login(@Valid @RequestBody AuthRequests.Login request) {
        return ApiResponse.ok(auth.login(request));
    }

    @PostMapping("/auth/code/send")
    public ApiResponse<Void> sendCode(@Valid @RequestBody AuthRequests.SendCode request) { codes.send(request.username(), request.purpose()); return ApiResponse.ok(null); }

    @PostMapping("/auth/code/login")
    public ApiResponse<AuthResponses.Authenticated> codeLogin(@Valid @RequestBody AuthRequests.CodeLogin request) {
        codes.verify(request.username(), "login", request.code());
        return ApiResponse.ok(auth.loginByCode(request.username(), request.keepSession()));
    }

    @PostMapping("/auth/password/verify")
    public ApiResponse<java.util.Map<String, String>> verifyPasswordReset(@Valid @RequestBody AuthRequests.PasswordVerify request) {
        codes.verify(request.username(), "reset", request.code());
        if (!auth.isVerifiedContact(request.username())) throw new com.tripmate.common.ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "INVALID_CODE", "验证码错误或账号未验证");
        String token = codes.createResetToken(request.username());
        return ApiResponse.ok(java.util.Map.of("resetToken", token));
    }

    @PostMapping("/auth/password/reset")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody AuthRequests.PasswordReset request) {
        codes.verifyResetToken(request.username(), request.resetToken());
        auth.resetPassword(request.username(), request.password());
        return ApiResponse.ok(null);
    }

    @PostMapping("/auth/logout")
    public ApiResponse<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        sessions.revoke(bearerToken(authorization));
        return ApiResponse.ok(null);
    }

    @GetMapping("/me")
    public ApiResponse<UserView> me(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.ok(auth.me(sessions.requireUserId(bearerToken(authorization))));
    }

    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        return authorization.substring(7).trim();
    }
}
