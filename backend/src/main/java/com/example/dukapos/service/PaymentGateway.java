package com.example.dukapos.service;

import java.math.BigDecimal;

public interface PaymentGateway {
    String initiateStkPush(String phoneNumber, BigDecimal amount, String reference);
    boolean queryStkStatus(String checkoutRequestId);
}
