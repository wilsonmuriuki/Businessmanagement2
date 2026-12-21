package com.example.dukapos.controller;

import com.example.dukapos.dto.SubscriptionDtos.*;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class BillingWebhookSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;
    @Autowired private SubscriptionInvoiceRepository invoiceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;

    @Value("${app.billing.webhookSecret:sec_token_dev_123}")
    private String webhookSecret;

    private UUID businessId;
    private UUID subscriptionId;
    private String checkoutRequestId;

    @BeforeEach
    void setUp() {
        invoiceRepository.deleteAll();
        subscriptionRepository.deleteAll();
        businessRepository.deleteAll();
        tokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User();
        user.setFullName("Test Owner");
        user.setEmail("owner@example.com");
        user.setPasswordHash("hash");
        user.setEmailVerified(true);
        user = userRepository.save(user);

        Business business = new Business();
        business.setName("Webhook Test Shop");
        business.setBusinessType("Duka");
        business.setLocation("Nairobi");
        business.setContactPhone("254711111111");
        business.setCurrencyCode("KES");
        business.setCreatedByUserId(user.getId());
        business = businessRepository.save(business);
        businessId = business.getId();

        Instant now = Instant.now();
        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(businessId);
        sub.setPlanCode("STANDARD_MONTHLY");
        sub.setStatus("PENDING_PAYMENT");
        sub.setMonthlyAmount(new BigDecimal("300.00"));
        sub.setCurrencyCode("KES");
        sub.setCurrentPeriodStart(null);
        sub.setCurrentPeriodEnd(null);
        sub = subscriptionRepository.save(sub);
        subscriptionId = sub.getId();

        checkoutRequestId = "ws_CO_" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        SubscriptionInvoice invoice = new SubscriptionInvoice();
        invoice.setBusinessId(businessId);
        invoice.setSubscriptionId(subscriptionId);
        invoice.setAmount(new BigDecimal("300.00"));
        invoice.setCurrencyCode("KES");
        invoice.setBillingPeriodStart(now);
        invoice.setBillingPeriodEnd(now.plus(30, ChronoUnit.DAYS));
        invoice.setStatus("PENDING");
        invoice.setCheckoutRequestId(checkoutRequestId);
        invoiceRepository.save(invoice);
    }

    private MpesaWebhookPayload buildSuccessPayload(String checkoutId, BigDecimal amount, String receipt) {
        MpesaWebhookPayload payload = new MpesaWebhookPayload();
        MpesaWebhookPayload.DarajaStkBody body = new MpesaWebhookPayload.DarajaStkBody();
        DarajaStkCallback callback = new DarajaStkCallback();
        callback.setCheckoutRequestID(checkoutId);
        callback.setResultCode(0);
        callback.setResultDesc("The service request is processed successfully.");

        DarajaCallbackMetadata metadata = new DarajaCallbackMetadata();
        List<DarajaCallbackItem> items = new ArrayList<>();

        DarajaCallbackItem itemAmt = new DarajaCallbackItem();
        itemAmt.setName("Amount");
        itemAmt.setValue(amount);
        items.add(itemAmt);

        DarajaCallbackItem itemReceipt = new DarajaCallbackItem();
        itemReceipt.setName("MpesaReceiptNumber");
        itemReceipt.setValue(receipt);
        items.add(itemReceipt);

        metadata.setItem(items);
        callback.setCallbackMetadata(metadata);
        body.setStkCallback(callback);
        payload.setBody(body);
        return payload;
    }

    @Test
    void testWrongSecretReturns403() throws Exception {
        MpesaWebhookPayload payload = buildSuccessPayload(checkoutRequestId, new BigDecimal("300.00"), "QHX123456");

        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/invalid_token_xyz")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden());
    }

    @Test
    void testOldRouteWithoutSecretReturns404() throws Exception {
        MpesaWebhookPayload payload = buildSuccessPayload(checkoutRequestId, new BigDecimal("300.00"), "QHX123456");

        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound());
    }

    @Test
    void testCorrectSecretUnknownCheckoutIdReturns200Ignored() throws Exception {
        MpesaWebhookPayload payload = buildSuccessPayload("ws_CO_unknown_9999", new BigDecimal("300.00"), "QHX123456");

        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/" + webhookSecret)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        BusinessSubscription sub = subscriptionRepository.findById(subscriptionId).orElseThrow();
        assertEquals("PENDING_PAYMENT", sub.getStatus());
        assertNull(sub.getCurrentPeriodStart());
        assertNull(sub.getCurrentPeriodEnd());
    }

    @Test
    void testRealShapedDarajaSuccessActivatesOnceAndReplayDoesNotExtendTwice() throws Exception {
        BusinessSubscription initialSub = subscriptionRepository.findById(subscriptionId).orElseThrow();
        assertNull(initialSub.getCurrentPeriodStart());
        assertNull(initialSub.getCurrentPeriodEnd());

        MpesaWebhookPayload payload = buildSuccessPayload(checkoutRequestId, new BigDecimal("300.00"), "QHX100200");

        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/" + webhookSecret)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        BusinessSubscription sub = subscriptionRepository.findById(subscriptionId).orElseThrow();
        assertEquals("ACTIVE", sub.getStatus());
        assertNotNull(sub.getCurrentPeriodStart());
        assertNotNull(sub.getCurrentPeriodEnd());
        Instant firstEnd = sub.getCurrentPeriodEnd();

        // Replay exact same payload
        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/" + webhookSecret)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        BusinessSubscription subReplayed = subscriptionRepository.findById(subscriptionId).orElseThrow();
        assertEquals(firstEnd, subReplayed.getCurrentPeriodEnd());
    }

    @Test
    void testConcurrentDuplicateCallbacksActivateOnce() throws Exception {
        MpesaWebhookPayload payload = buildSuccessPayload(checkoutRequestId, new BigDecimal("300.00"), "QHX777888");
        String payloadJson = objectMapper.writeValueAsString(payload);

        CompletableFuture<Void> call1 = CompletableFuture.runAsync(() -> {
            try {
                mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/" + webhookSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadJson))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                fail("Call 1 failed with exception: " + e.getMessage());
            }
        });

        CompletableFuture<Void> call2 = CompletableFuture.runAsync(() -> {
            try {
                mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/" + webhookSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadJson))
                        .andExpect(status().isOk());
            } catch (Exception e) {
                fail("Call 2 failed with exception: " + e.getMessage());
            }
        });

        CompletableFuture.allOf(call1, call2).join();

        SubscriptionInvoice inv = invoiceRepository.findByCheckoutRequestId(checkoutRequestId).orElseThrow();
        assertEquals("PAID", inv.getStatus());
        BusinessSubscription sub = subscriptionRepository.findById(subscriptionId).orElseThrow();
        assertEquals("ACTIVE", sub.getStatus());

        List<SubscriptionInvoice> paidInvoices = invoiceRepository.findAll().stream()
                .filter(i -> "PAID".equals(i.getStatus()) && "QHX777888".equals(i.getProviderReceiptNumber()))
                .collect(Collectors.toList());
        assertEquals(1, paidInvoices.size());

        long daysBetween = ChronoUnit.DAYS.between(sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd());
        assertTrue(daysBetween >= 29 && daysBetween <= 31);
    }

    @Test
    void testActiveShopRenewingBeforeExpiryExtendsFromCurrentEnd() throws Exception {
        Instant currentEnd = Instant.now().plus(10, ChronoUnit.DAYS);
        BusinessSubscription sub = subscriptionRepository.findById(subscriptionId).orElseThrow();
        sub.setStatus("ACTIVE");
        sub.setCurrentPeriodStart(Instant.now().minus(20, ChronoUnit.DAYS));
        sub.setCurrentPeriodEnd(currentEnd);
        subscriptionRepository.save(sub);

        String renewalCheckoutId = "ws_CO_renew_" + UUID.randomUUID().toString().substring(0, 8);
        SubscriptionInvoice invoice = new SubscriptionInvoice();
        invoice.setBusinessId(businessId);
        invoice.setSubscriptionId(subscriptionId);
        invoice.setAmount(new BigDecimal("300.00"));
        invoice.setCurrencyCode("KES");
        invoice.setBillingPeriodStart(currentEnd);
        invoice.setBillingPeriodEnd(currentEnd.plus(30, ChronoUnit.DAYS));
        invoice.setStatus("PENDING");
        invoice.setCheckoutRequestId(renewalCheckoutId);
        invoiceRepository.save(invoice);

        MpesaWebhookPayload payload = buildSuccessPayload(renewalCheckoutId, new BigDecimal("300.00"), "QHX999777");

        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/" + webhookSecret)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        BusinessSubscription updatedSub = subscriptionRepository.findById(subscriptionId).orElseThrow();
        assertEquals("ACTIVE", updatedSub.getStatus());
        long daysUntilEnd = ChronoUnit.DAYS.between(Instant.now(), updatedSub.getCurrentPeriodEnd());
        assertTrue(daysUntilEnd >= 39 && daysUntilEnd <= 41);
    }

    @Test
    void testWrongAmountDoesNotActivate() throws Exception {
        MpesaWebhookPayload payload = buildSuccessPayload(checkoutRequestId, new BigDecimal("100.00"), "QHX999888");

        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/" + webhookSecret)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        BusinessSubscription sub = subscriptionRepository.findById(subscriptionId).orElseThrow();
        assertEquals("PENDING_PAYMENT", sub.getStatus());
    }
}
