package com.example.dukapos.service;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.UUID;

@Component
public class StubPaymentGateway implements PaymentGateway {
    @Override
    public String initiateStkPush(String phoneNumber, BigDecimal amount, String reference) {
        return "ws_CO_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }

    @Override
    public boolean queryStkStatus(String checkoutRequestId) {
        return checkoutRequestId != null && checkoutRequestId.startsWith("ws_CO_");
    }
}
