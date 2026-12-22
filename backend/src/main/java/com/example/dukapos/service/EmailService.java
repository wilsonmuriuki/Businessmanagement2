package com.example.dukapos.service;

public interface EmailService {
    void sendVerificationEmail(String toEmail, String fullName, String verificationLink);
    void sendInvitationEmail(String toEmail, String businessName, String role, String invitationLink);
    void sendPasswordResetEmail(String toEmail, String fullName, String resetToken);
}
