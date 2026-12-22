package com.example.dukapos.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class ResendEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(ResendEmailService.class);

    @Value("${app.email.resend-api-key:}")
    private String resendApiKey;

    @Value("${app.email.from:Ruvo <onboarding@resend.dev>}")
    private String emailFrom;

    private final RestClient restClient;

    public ResendEmailService() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.resend.com")
                .build();
    }

    @Override
    public void sendVerificationEmail(String toEmail, String fullName, String verificationLink) {
        if (resendApiKey == null || resendApiKey.isBlank()) {
            log.info("[DEV/TEST] RESEND_API_KEY is not configured. Verification email link for {}: {}", toEmail, verificationLink);
            return;
        }

        String htmlContent = "<!DOCTYPE html>"
                + "<html>"
                + "<head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"></head>"
                + "<body style=\"font-family: Arial, sans-serif; background-color: #0D1110; color: #ffffff; padding: 20px;\">"
                + "<div style=\"max-width: 500px; margin: 0 auto; background-color: #1E2321; padding: 30px; border-radius: 8px; border: 1px solid #333;\">"
                + "<h2 style=\"color: #00B86B; margin-top: 0;\">Verify your Ruvo Account</h2>"
                + "<p>Hi " + (fullName != null ? fullName : "there") + ",</p>"
                + "<p>Thank you for registering with Ruvo. Please click the button below to verify your email address and activate your account:</p>"
                + "<div style=\"text-align: center; margin: 30px 0;\">"
                + "<a href=\"" + verificationLink + "\" style=\"background-color: #00B86B; color: #ffffff; padding: 12px 24px; border-radius: 6px; text-decoration: none; font-weight: bold; display: inline-block;\">Verify Email Address</a>"
                + "</div>"
                + "<p style=\"font-size: 12px; color: #aaaaaa;\">If you did not create a Ruvo account, you can safely ignore this email.</p>"
                + "<hr style=\"border: none; border-top: 1px solid #333; margin: 20px 0;\">"
                + "<p style=\"font-size: 11px; color: #777777;\">Link: <a href=\"" + verificationLink + "\" style=\"color: #00B86B;\">" + verificationLink + "</a></p>"
                + "</div>"
                + "</body>"
                + "</html>";

        Map<String, Object> payload = Map.of(
                "from", emailFrom,
                "to", List.of(toEmail),
                "subject", "Verify your Ruvo Email",
                "html", htmlContent
        );

        try {
            restClient.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + resendApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Successfully sent verification email to {}", toEmail);
        } catch (Exception ex) {
            log.error("Failed to send verification email via Resend API to {}: {}", toEmail, ex.getMessage());
        }
    }

    @Override
    public void sendInvitationEmail(String toEmail, String businessName, String role, String invitationLink) {
        if (resendApiKey == null || resendApiKey.isBlank()) {
            log.info("[DEV/TEST] RESEND_API_KEY is not configured. Invitation link for {} to join {}: {}", toEmail, businessName, invitationLink);
            return;
        }

        String htmlContent = "<!DOCTYPE html>"
                + "<html>"
                + "<head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"></head>"
                + "<body style=\"font-family: Arial, sans-serif; background-color: #0D1110; color: #ffffff; padding: 20px;\">"
                + "<div style=\"max-width: 500px; margin: 0 auto; background-color: #1E2321; padding: 30px; border-radius: 8px; border: 1px solid #333;\">"
                + "<h2 style=\"color: #00B86B; margin-top: 0;\">You're Invited to Join " + businessName + "</h2>"
                + "<p>Hello,</p>"
                + "<p>You have been invited to join <strong>" + businessName + "</strong> as a <strong>" + role + "</strong> on Ruvo.</p>"
                + "<div style=\"text-align: center; margin: 30px 0;\">"
                + "<a href=\"" + invitationLink + "\" style=\"background-color: #00B86B; color: #ffffff; padding: 12px 24px; border-radius: 6px; text-decoration: none; font-weight: bold; display: inline-block;\">Accept Invitation</a>"
                + "</div>"
                + "<p style=\"font-size: 12px; color: #aaaaaa;\">If you do not have a Ruvo account with this email, please register first using this email address.</p>"
                + "<hr style=\"border: none; border-top: 1px solid #333; margin: 20px 0;\">"
                + "<p style=\"font-size: 11px; color: #777777;\">Link: <a href=\"" + invitationLink + "\" style=\"color: #00B86B;\">" + invitationLink + "</a></p>"
                + "</div>"
                + "</body>"
                + "</html>";

        Map<String, Object> payload = Map.of(
                "from", emailFrom,
                "to", List.of(toEmail),
                "subject", "Invitation to join " + businessName + " on Ruvo",
                "html", htmlContent
        );

        try {
            restClient.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + resendApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Successfully sent employee invitation email to {}", toEmail);
        } catch (Exception ex) {
            log.error("Failed to send invitation email via Resend API to {}: {}", toEmail, ex.getMessage());
        }
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String fullName, String resetLink) {
        if (resendApiKey == null || resendApiKey.isBlank()) {
            log.info("[DEV/TEST] RESEND_API_KEY is not configured. Password reset link for {}: {}", toEmail, resetLink);
            return;
        }

        String htmlContent = "<!DOCTYPE html>"
                + "<html>"
                + "<head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"></head>"
                + "<body style=\"font-family: Arial, sans-serif; background-color: #0D1110; color: #ffffff; padding: 20px;\">"
                + "<div style=\"max-width: 500px; margin: 0 auto; background-color: #1E2321; padding: 30px; border-radius: 8px; border: 1px solid #333;\">"
                + "<h2 style=\"color: #00B86B; margin-top: 0;\">Reset your Ruvo Password</h2>"
                + "<p>Hi " + (fullName != null ? fullName : "there") + ",</p>"
                + "<p>We received a request to reset your password for your Ruvo account. Please click the button below to set a new password:</p>"
                + "<div style=\"text-align: center; margin: 30px 0;\">"
                + "<a href=\"" + resetLink + "\" style=\"background-color: #00B86B; color: #ffffff; padding: 12px 24px; border-radius: 6px; text-decoration: none; font-weight: bold; display: inline-block;\">Reset Password</a>"
                + "</div>"
                + "<p style=\"font-size: 12px; color: #aaaaaa;\">If you did not request a password reset, you can safely ignore this email.</p>"
                + "<hr style=\"border: none; border-top: 1px solid #333; margin: 20px 0;\">"
                + "<p style=\"font-size: 11px; color: #777777;\">Link: <a href=\"" + resetLink + "\" style=\"color: #00B86B;\">" + resetLink + "</a></p>"
                + "</div>"
                + "</body>"
                + "</html>";

        Map<String, Object> payload = Map.of(
                "from", emailFrom,
                "to", List.of(toEmail),
                "subject", "Reset your Ruvo Password",
                "html", htmlContent
        );

        try {
            restClient.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + resendApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Successfully sent password reset email to {}", toEmail);
        } catch (Exception ex) {
            log.error("Failed to send password reset email via Resend API to {}: {}", toEmail, ex.getMessage());
        }
    }
}
