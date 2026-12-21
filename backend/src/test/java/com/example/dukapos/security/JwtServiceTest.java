package com.example.dukapos.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class JwtServiceTest {

    @Autowired
    private JwtService jwtService;

    @Test
    void testShortSecretFailsValidationInProd() {
        assertThrows(IllegalStateException.class, () -> jwtService.validateSecret("short_secret", List.of("prod")));
    }

    @Test
    void testPlaceholderSecretFailsValidationInProd() {
        assertThrows(IllegalStateException.class, () -> jwtService.validateSecret("change-me-to-a-64-byte-base64-secret-key-for-local-dev-only", List.of("prod")));
    }

    @Test
    void testBlankSecretFailsValidationInProd() {
        assertThrows(IllegalStateException.class, () -> jwtService.validateSecret(" ", List.of("prod")));
    }

    @Test
    void testValidSecretPassesValidationInProd() {
        assertDoesNotThrow(() -> jwtService.validateSecret("this_is_a_very_secure_long_production_secret_12345", List.of("prod")));
    }
}
