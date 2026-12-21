package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.SubscriptionDtos.*;
import com.example.dukapos.service.BillingService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
public class BillingController {

    private final BillingService billingService;

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/api/v1/businesses/{businessId}/subscription")
    public ResponseEntity<ApiResponse<SubscriptionStatusResponse>> getSubscriptionStatus(
            Authentication authentication,
            @PathVariable UUID businessId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        SubscriptionStatusResponse response = billingService.getSubscriptionStatus(businessId, userId);
        return ResponseEntity.ok(ApiResponse.success("Subscription status fetched successfully", response));
    }

    @PostMapping("/api/v1/businesses/{businessId}/subscription/renew")
    public ResponseEntity<ApiResponse<Map<String, String>>> renewSubscription(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody RenewSubscriptionRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        String checkoutReqId = billingService.renewSubscription(businessId, userId, request);
        return ResponseEntity.ok(ApiResponse.success("STK push initiated successfully", Map.of("checkoutRequestId", checkoutReqId)));
    }

    @PostMapping("/api/v1/billing/webhooks/mpesa/{secretToken}")
    public ResponseEntity<ApiResponse<Void>> mpesaWebhook(
            @PathVariable String secretToken,
            @RequestBody MpesaWebhookPayload payload
    ) {
        billingService.processMpesaWebhook(secretToken, payload);
        return ResponseEntity.ok(ApiResponse.success("Webhook processed successfully", null));
    }
}
