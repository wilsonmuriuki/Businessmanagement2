package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.AuthDtos.*;
import com.example.dukapos.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<Map<String, String>>> register(@Valid @RequestBody RegisterRequest request) {
        String tokenOrMsg = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Registration successful. Please verify your email.", Map.of("devToken", tokenOrMsg)));
    }

    @GetMapping("/verify-email")
    public ResponseEntity<?> verifyEmailGet(@RequestParam("token") String token,
                                            @RequestHeader(value = "Accept", required = false) String acceptHeader) {
        try {
            authService.verifyEmail(token);
            if (acceptHeader != null && acceptHeader.contains(MediaType.APPLICATION_JSON_VALUE)) {
                return ResponseEntity.ok(ApiResponse.success("Email verified successfully", null));
            }
            String html = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"><title>Email Verified - Duka POS</title><style>body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background-color: #121212; color: #ffffff; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; padding: 20px; box-sizing: border-box; } .card { background: #1e1e1e; padding: 40px 30px; border-radius: 12px; text-align: center; max-width: 400px; width: 100%; border: 1px solid #333; box-shadow: 0 4px 20px rgba(0,0,0,0.5); } .icon { width: 64px; height: 64px; background: #10b98122; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; color: #10b981; font-size: 32px; margin-bottom: 20px; } h1 { margin: 0 0 10px; font-size: 22px; color: #ffffff; } p { color: #a0a0a0; font-size: 14px; line-height: 1.5; margin-bottom: 25px; }</style></head><body><div class=\"card\"><div class=\"icon\">✓</div><h1>Email Verified Successfully!</h1><p>Your Duka POS account is now fully verified. You can return to the Duka POS app and log in.</p></div></body></html>";
            return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html);
        } catch (Exception e) {
            if (acceptHeader != null && acceptHeader.contains(MediaType.APPLICATION_JSON_VALUE)) {
                return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
            }
            String errorHtml = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"><title>Verification Failed - Duka POS</title><style>body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background-color: #121212; color: #ffffff; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; padding: 20px; box-sizing: border-box; } .card { background: #1e1e1e; padding: 40px 30px; border-radius: 12px; text-align: center; max-width: 400px; width: 100%; border: 1px solid #333; box-shadow: 0 4px 20px rgba(0,0,0,0.5); } .icon { width: 64px; height: 64px; background: #ef444422; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; color: #ef4444; font-size: 32px; margin-bottom: 20px; } h1 { margin: 0 0 10px; font-size: 22px; color: #ffffff; } p { color: #a0a0a0; font-size: 14px; line-height: 1.5; margin-bottom: 25px; }</style></head><body><div class=\"card\"><div class=\"icon\">✕</div><h1>Verification Link Invalid</h1><p>This verification link is invalid, expired, or has already been used. Please open the Duka POS app to request a new link.</p></div></body></html>";
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML).body(errorHtml);
        }
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request.getToken());
        return ResponseEntity.ok(ApiResponse.success("Email verified successfully", null));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<ApiResponse<Map<String, String>>> resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        String tokenOrMsg = authService.resendVerification(request.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Verification email processed", Map.of("devToken", tokenOrMsg)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String deviceInfo = httpRequest.getHeader("User-Agent");
        try {
            AuthResponse response = authService.login(request, deviceInfo);
            return ResponseEntity.ok(ApiResponse.success("Login successful", response));
        } catch (SecurityException e) {
            if ("EMAIL_NOT_VERIFIED".equals(e.getMessage())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponse.error("EMAIL_NOT_VERIFIED"));
            }
            throw e;
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshRequest request, HttpServletRequest httpRequest) {
        String deviceInfo = httpRequest.getHeader("User-Agent");
        AuthResponse response = authService.refresh(request.getRefreshToken(), deviceInfo);
        return ResponseEntity.ok(ApiResponse.success("Token refreshed successfully", response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully", null));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Map<String, String>>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        String tokenOrMsg = authService.forgotPassword(request.getEmail());
        Map<String, String> data = tokenOrMsg != null ? Map.of("devToken", tokenOrMsg) : Map.of("devToken", "");
        return ResponseEntity.ok(ApiResponse.success("If an account exists with this email, password reset instructions have been sent.", data));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success("Password reset successfully", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> getCurrentUser(Authentication authentication) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        UserDto userDto = authService.getCurrentUser(userId);
        return ResponseEntity.ok(ApiResponse.success("Current user fetched", userDto));
    }
}
