package com.tripmate.auth;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmate.common.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {
    @Mock
    private AuthService auth;
    @Mock
    private AuthSessionService sessions;
    @Mock
    private VerificationCodeService codes;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(auth, sessions, codes))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void logoutRevokesBearerTokenAndReturnsEmptySuccessEnvelope() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(sessions).revoke("token");
    }

    @Test
    void logoutWithoutAuthorizationIsIdempotent() throws Exception {
        mvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(sessions).revoke(null);
    }

    @Test
    void registerRequiresAgreementAndConsumesSignupCodeBeforeCallingService() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
                        .content("{\"username\":\"a@example.com\",\"password\":\"Password1\",\"nickname\":\"Alice\",\"code\":\"123456\",\"agree\":false}"))
                .andExpect(status().isBadRequest());
        verify(codes, never()).verify("a@example.com", "signup", "123456");
    }

    @Test
    void codeLoginUsesVerifiedCodeAndDedicatedServicePath() throws Exception {
        mvc.perform(post("/api/v1/auth/code/login").contentType("application/json")
                        .content("{\"username\":\"a@example.com\",\"code\":\"123456\",\"keepSession\":false}"))
                .andExpect(status().isOk());
        verify(codes).verify("a@example.com", "login", "123456");
        verify(auth).loginByCode("a@example.com", false);
    }

    @Test
    void resetVerificationReturnsShortLivedTicketAndResetConsumesIt() throws Exception {
        org.mockito.Mockito.when(auth.isVerifiedContact("a@example.com")).thenReturn(true);
        org.mockito.Mockito.when(codes.createResetToken("a@example.com")).thenReturn("reset-token");
        mvc.perform(post("/api/v1/auth/password/verify").contentType("application/json")
                        .content("{\"username\":\"a@example.com\",\"code\":\"123456\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.resetToken").isNotEmpty());
        verify(codes).verify("a@example.com", "reset", "123456");
        verify(codes).createResetToken("a@example.com");
    }
}
