package com.example.dukapos.controller;

import com.example.dukapos.dto.AuthDtos;
import com.example.dukapos.dto.AuthDtos.LoginRequest;
import com.example.dukapos.dto.AuthDtos.RegisterRequest;
import com.example.dukapos.dto.AuthDtos.ResendVerificationRequest;
import com.example.dukapos.model.EmailVerificationToken;
import com.example.dukapos.model.User;
import com.example.dukapos.repository.EmailVerificationTokenRepository;
import com.example.dukapos.repository.PasswordResetTokenRepository;
import com.example.dukapos.repository.RefreshTokenRepository;
import com.example.dukapos.repository.UserRepository;
import com.example.dukapos.service.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class EmailVerificationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockBean private EmailService emailService;

    @BeforeEach
    void setUp() {
        passwordResetTokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        tokenRepository.deleteAll();
        userRepository.deleteAll();
        reset(emailService);
    }

    @Test
    void testRegisterUnverifiedAndLoginBlockedThenVerifiedViaTokenAndLoginSucceeds() throws Exception {
        RegisterRequest regReq = new RegisterRequest();
        regReq.setFullName("Test User");
        regReq.setEmail("flow@example.com");
        regReq.setPassword("password123");

        // 1. Register
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(regReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));

        // Verify email was sent and user is unverified
        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(1)).sendVerificationEmail(eq("flow@example.com"), eq("Test User"), linkCaptor.capture());
        String verificationLink = linkCaptor.getValue();
        assertNotNull(verificationLink);
        assertTrue(verificationLink.contains("token="));

        String token = verificationLink.substring(verificationLink.indexOf("token=") + 6);

        User user = userRepository.findByEmailIgnoreCase("flow@example.com").orElseThrow();
        assertFalse(user.isEmailVerified());

        // 2. Login while unverified -> 403 EMAIL_NOT_VERIFIED
        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("flow@example.com");
        loginReq.setPassword("password123");

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("EMAIL_NOT_VERIFIED"));

        // 3. Verify email via GET endpoint
        mockMvc.perform(get("/api/v1/auth/verify-email")
                .param("token", token)
                .header("Accept", MediaType.APPLICATION_JSON_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        user = userRepository.findByEmailIgnoreCase("flow@example.com").orElseThrow();
        assertTrue(user.isEmailVerified());

        // 4. Login after verification -> succeeds
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").exists());
    }

    @Test
    void testExpiredAndReusedTokensRejected() throws Exception {
        User user = new User();
        user.setFullName("Token Test");
        user.setEmail("tokens@example.com");
        user.setPasswordHash(passwordEncoder.encode("password123"));
        user.setEmailVerified(false);
        user = userRepository.save(user);

        // Create expired token
        EmailVerificationToken expiredToken = new EmailVerificationToken();
        expiredToken.setUser(user);
        expiredToken.setTokenHash("expired_hash_123");
        expiredToken.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        tokenRepository.save(expiredToken);

        mockMvc.perform(get("/api/v1/auth/verify-email")
                .param("token", "raw_expired_token")
                .header("Accept", MediaType.APPLICATION_JSON_VALUE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Create used token
        EmailVerificationToken usedToken = new EmailVerificationToken();
        usedToken.setUser(user);
        usedToken.setTokenHash("used_hash_123");
        usedToken.setExpiresAt(Instant.now().plus(1, ChronoUnit.DAYS));
        usedToken.setUsedAt(Instant.now());
        tokenRepository.save(usedToken);

        mockMvc.perform(get("/api/v1/auth/verify-email")
                .param("token", "raw_used_token")
                .header("Accept", MediaType.APPLICATION_JSON_VALUE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void testResendVerificationIssuesNewToken() throws Exception {
        User user = new User();
        user.setFullName("Resend Test");
        user.setEmail("resend@example.com");
        user.setPasswordHash(passwordEncoder.encode("password123"));
        user.setEmailVerified(false);
        userRepository.save(user);

        ResendVerificationRequest req = new ResendVerificationRequest();
        req.setEmail("resend@example.com");

        mockMvc.perform(post("/api/v1/auth/resend-verification")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(emailService, times(1)).sendVerificationEmail(eq("resend@example.com"), eq("Resend Test"), anyString());
    }

    @Test
    void testForgotPasswordSendsEmailViaResend() throws Exception {
        User user = new User();
        user.setFullName("Forgot Password Test");
        user.setEmail("forgot@example.com");
        user.setPasswordHash(passwordEncoder.encode("password123"));
        user.setEmailVerified(true);
        userRepository.save(user);

        AuthDtos.ForgotPasswordRequest req = new AuthDtos.ForgotPasswordRequest();
        req.setEmail("forgot@example.com");

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(emailService, times(1)).sendPasswordResetEmail(eq("forgot@example.com"), eq("Forgot Password Test"), anyString());
    }
}
