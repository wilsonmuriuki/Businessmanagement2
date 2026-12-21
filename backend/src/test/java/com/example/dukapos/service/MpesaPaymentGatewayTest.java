package com.example.dukapos.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class MpesaPaymentGatewayTest {

    @Autowired
    private MpesaPaymentGateway mpesaPaymentGateway;

    @Test
    void testCallbackUrlMatchesControllerRoute() {
        String callbackUrl = mpesaPaymentGateway.buildCallbackUrl();
        assertNotNull(callbackUrl);
        assertTrue(callbackUrl.contains("/api/v1/billing/webhooks/mpesa/"));
        assertTrue(callbackUrl.startsWith("https://"));
    }
}
