package com.example.dukapos.service;

public interface EmailService {
    void sendVerificationEmail(String toEmail, String fullName, String verificationLink);
}
