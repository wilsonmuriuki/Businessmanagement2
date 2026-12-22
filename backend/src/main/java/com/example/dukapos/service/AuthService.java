package com.example.dukapos.service;

import com.example.dukapos.dto.AuthDtos.*;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import com.example.dukapos.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;

    @Value("${app.public-base-url:https://businessmanagement2-production.up.railway.app}")
    private String publicBaseUrl;

    @Value("${app.auth.reset-token-ttl-minutes:30}")
    private long resetTtlMinutes;

    @Value("${app.jwt.refresh-token-ttl-days:30}")
    private long refreshTtlDays;

    @Value("${app.auth.dev-expose-tokens:false}")
    private boolean devExposeTokens;

    public AuthService(UserRepository userRepository,
                       EmailVerificationTokenRepository emailVerificationTokenRepository,
                       PasswordResetTokenRepository passwordResetTokenRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       EmailService emailService) {
        this.userRepository = userRepository;
        this.emailVerificationTokenRepository = emailVerificationTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
    }

    private String generateRandomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Hex(String base) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(base.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Transactional
    public String register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
            throw new IllegalArgumentException("Email is already registered");
        }

        User user = new User();
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setEmailVerified(false);
        user.setEmailVerifiedAt(null);
        userRepository.save(user);

        try {
            emailVerificationTokenRepository.deleteByUser(user);
        } catch (Exception ignored) {}

        String rawToken = generateRandomToken();
        EmailVerificationToken verificationToken = new EmailVerificationToken();
        verificationToken.setUser(user);
        verificationToken.setTokenHash(sha256Hex(rawToken));
        verificationToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        verificationToken.setUsedAt(null);
        emailVerificationTokenRepository.save(verificationToken);

        try {
            String link = publicBaseUrl + "/api/v1/auth/verify-email?token=" + rawToken;
            emailService.sendVerificationEmail(user.getEmail(), user.getFullName(), link);
        } catch (Exception ignored) {}

        return devExposeTokens ? rawToken : "Registration successful. Please verify your email.";
    }

    @Transactional
    public void verifyEmail(String rawToken) {
        String tokenHash = sha256Hex(rawToken);
        EmailVerificationToken verificationToken = emailVerificationTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired verification token"));

        if (verificationToken.getUsedAt() != null || verificationToken.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Verification token has already been used or expired");
        }

        User user = verificationToken.getUser();
        user.setEmailVerified(true);
        user.setEmailVerifiedAt(Instant.now());
        userRepository.save(user);

        verificationToken.setUsedAt(Instant.now());
        emailVerificationTokenRepository.save(verificationToken);
    }

    @Transactional
    public String resendVerification(String email) {
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || user.isEmailVerified()) {
            return devExposeTokens ? "dummy-dev-token" : "If an unverified account exists, a verification email has been sent.";
        }

        try {
            emailVerificationTokenRepository.deleteByUser(user);
        } catch (Exception ignored) {}

        String rawToken = generateRandomToken();
        EmailVerificationToken verificationToken = new EmailVerificationToken();
        verificationToken.setUser(user);
        verificationToken.setTokenHash(sha256Hex(rawToken));
        verificationToken.setExpiresAt(Instant.now().plus(24, ChronoUnit.HOURS));
        verificationToken.setUsedAt(null);
        emailVerificationTokenRepository.save(verificationToken);

        try {
            String link = publicBaseUrl + "/api/v1/auth/verify-email?token=" + rawToken;
            emailService.sendVerificationEmail(user.getEmail(), user.getFullName(), link);
        } catch (Exception ignored) {}

        return devExposeTokens ? rawToken : "Verification email sent.";
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String deviceInfo) {
        User user = userRepository.findByEmailIgnoreCase(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        if (!user.isEmailVerified()) {
            throw new SecurityException("EMAIL_NOT_VERIFIED");
        }

        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail());
        String rawRefresh = generateRandomToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(sha256Hex(rawRefresh));
        refreshToken.setDeviceInfo(deviceInfo);
        refreshToken.setExpiresAt(Instant.now().plus(refreshTtlDays, ChronoUnit.DAYS));
        refreshTokenRepository.save(refreshToken);

        UserDto userDto = new UserDto(user.getId().toString(), user.getFullName(), user.getEmail(), user.isEmailVerified());
        return new AuthResponse(accessToken, rawRefresh, userDto, null);
    }

    @Transactional
    public AuthResponse refresh(String rawRefresh, String deviceInfo) {
        String tokenHash = sha256Hex(rawRefresh);
        RefreshToken oldToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));

        if (oldToken.getRevokedAt() != null) {
            List<RefreshToken> activeTokens = refreshTokenRepository.findAllByUserAndRevokedAtIsNull(oldToken.getUser());
            for (RefreshToken t : activeTokens) {
                t.setRevokedAt(Instant.now());
                refreshTokenRepository.save(t);
            }
            throw new SecurityException("Refresh token reuse detected. All sessions revoked.");
        }

        if (oldToken.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Refresh token expired");
        }

        User user = oldToken.getUser();
        oldToken.setRevokedAt(Instant.now());

        String newRawRefresh = generateRandomToken();
        RefreshToken newToken = new RefreshToken();
        newToken.setUser(user);
        newToken.setTokenHash(sha256Hex(newRawRefresh));
        newToken.setDeviceInfo(deviceInfo);
        newToken.setExpiresAt(Instant.now().plus(refreshTtlDays, ChronoUnit.DAYS));
        refreshTokenRepository.save(newToken);

        oldToken.setReplacedByTokenId(newToken.getId());
        refreshTokenRepository.save(oldToken);

        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail());
        UserDto userDto = new UserDto(user.getId().toString(), user.getFullName(), user.getEmail(), user.isEmailVerified());

        return new AuthResponse(accessToken, newRawRefresh, userDto, null);
    }

    @Transactional
    public void logout(String rawRefresh) {
        if (rawRefresh == null) return;
        String tokenHash = sha256Hex(rawRefresh);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            token.setRevokedAt(Instant.now());
            refreshTokenRepository.save(token);
        });
    }

    @Transactional
    public String forgotPassword(String email) {
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            return devExposeTokens ? "dummy-reset-token" : "If an account exists with this email, password reset instructions have been sent.";
        }

        try {
            passwordResetTokenRepository.deleteByUser(user);
        } catch (Exception ignored) {}

        String rawToken = generateRandomToken();
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(sha256Hex(rawToken));
        resetToken.setExpiresAt(Instant.now().plus(resetTtlMinutes, ChronoUnit.MINUTES));
        passwordResetTokenRepository.save(resetToken);

        try {
            String link = publicBaseUrl + "/api/v1/auth/reset-password?token=" + rawToken;
            emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), link);
        } catch (Exception ignored) {}

        return devExposeTokens ? rawToken : "If an account exists with this email, password reset instructions have been sent.";
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String tokenHash = sha256Hex(request.getToken());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset token"));

        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Token has already been used or expired");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        resetToken.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(resetToken);

        List<RefreshToken> activeTokens = refreshTokenRepository.findAllByUserAndRevokedAtIsNull(user);
        for (RefreshToken t : activeTokens) {
            t.setRevokedAt(Instant.now());
            refreshTokenRepository.save(t);
        }
    }

    public UserDto getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return new UserDto(user.getId().toString(), user.getFullName(), user.getEmail(), user.isEmailVerified());
    }
}
