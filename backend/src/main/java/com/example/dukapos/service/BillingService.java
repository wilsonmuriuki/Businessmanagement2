package com.example.dukapos.service;

import com.example.dukapos.dto.SubscriptionDtos.*;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.BusinessSubscription;
import com.example.dukapos.model.SubscriptionInvoice;
import com.example.dukapos.repository.BusinessSubscriptionRepository;
import com.example.dukapos.repository.SubscriptionInvoiceRepository;
import com.example.dukapos.security.MembershipGuard;
import com.example.dukapos.security.SubscriptionAccessGuard;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);

    private final BusinessSubscriptionRepository subscriptionRepository;
    private final SubscriptionInvoiceRepository invoiceRepository;
    private final PaymentGateway paymentGateway;
    private final MembershipGuard membershipGuard;
    private final SubscriptionAccessGuard subscriptionAccessGuard;
    private final Environment environment;
    private final BillingActivationService activationService;

    @Value("${app.billing.webhookSecret:mysecret12d3}")
    private String webhookSecret;

    public BillingService(BusinessSubscriptionRepository subscriptionRepository,
                          SubscriptionInvoiceRepository invoiceRepository,
                          PaymentGateway paymentGateway,
                          MembershipGuard membershipGuard,
                          SubscriptionAccessGuard subscriptionAccessGuard,
                          Environment environment,
                          BillingActivationService activationService) {
        this.subscriptionRepository = subscriptionRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentGateway = paymentGateway;
        this.membershipGuard = membershipGuard;
        this.subscriptionAccessGuard = subscriptionAccessGuard;
        this.environment = environment;
        this.activationService = activationService;
    }

    @PostConstruct
    public void validateConfiguration() {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        boolean isDevOrTest = activeProfiles.contains("dev") || activeProfiles.contains("test");
        if (!isDevOrTest) {
            if (webhookSecret == null || webhookSecret.isBlank() || webhookSecret.trim().length() < 32) {
                throw new IllegalStateException("Production environment requires app.billing.webhookSecret to be configured with at least 32 characters");
            }
        }
    }

    public SubscriptionStatusResponse getSubscriptionStatus(UUID businessId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        BusinessSubscription sub = subscriptionRepository.findByBusinessId(businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found"));

        Instant now = Instant.now();
        long daysRemaining = 0;
        if (sub.getCurrentPeriodEnd() != null && sub.getCurrentPeriodEnd().isAfter(now)) {
            daysRemaining = ChronoUnit.DAYS.between(now, sub.getCurrentPeriodEnd());
        }

        boolean canWrite = subscriptionAccessGuard.canWrite(businessId);

        List<SubscriptionInvoice> invoices = invoiceRepository.findAllByBusinessIdOrderByCreatedAtDesc(businessId);
        List<InvoiceDto> invoiceDtos = invoices.stream().map(i -> new InvoiceDto(
                i.getId(), i.getAmount(), i.getCurrencyCode(), i.getBillingPeriodStart(), i.getBillingPeriodEnd(),
                i.getStatus(), i.getProviderReceiptNumber(), i.getPaidAt(), i.getCreatedAt()
        )).collect(Collectors.toList());

        return new SubscriptionStatusResponse(
                sub.getStatus(),
                sub.getMonthlyAmount(),
                sub.getCurrencyCode(),
                sub.getTrialEndsAt(),
                sub.getCurrentPeriodEnd(),
                daysRemaining,
                canWrite,
                invoiceDtos
        );
    }

    @Transactional
    public String renewSubscription(UUID businessId, UUID userId, RenewSubscriptionRequest request) {
        membershipGuard.verifyMembership(businessId, userId, "OWNER");
        BusinessSubscription sub = subscriptionRepository.findByBusinessId(businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found"));

        Instant periodStart = Instant.now();
        Instant periodEnd = periodStart.plus(30, ChronoUnit.DAYS);

        SubscriptionInvoice invoice = new SubscriptionInvoice();
        invoice.setBusinessId(businessId);
        invoice.setSubscriptionId(sub.getId());
        invoice.setAmount(sub.getMonthlyAmount());
        invoice.setCurrencyCode(sub.getCurrencyCode());
        invoice.setBillingPeriodStart(periodStart);
        invoice.setBillingPeriodEnd(periodEnd);
        invoice.setStatus("PENDING");

        String checkoutReqId = paymentGateway.initiateStkPush(request.getPhoneNumber(), sub.getMonthlyAmount(), "SUB-" + businessId);
        invoice.setCheckoutRequestId(checkoutReqId);
        invoiceRepository.save(invoice);

        return checkoutReqId;
    }

    public void processMpesaWebhook(String secretToken, MpesaWebhookPayload payload) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.error("Webhook rejected: app.billing.webhookSecret is not configured");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid webhook secret token");
        }

        byte[] providedBytes = secretToken != null ? secretToken.trim().getBytes(StandardCharsets.UTF_8) : new byte[0];
        byte[] expectedBytes = webhookSecret.trim().getBytes(StandardCharsets.UTF_8);

        if (providedBytes.length != expectedBytes.length || !MessageDigest.isEqual(providedBytes, expectedBytes)) {
            log.warn("Webhook rejected: secret token mismatch");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid webhook secret token");
        }

        if (payload == null) {
            log.info("Ignored webhook: null payload");
            return;
        }

        String checkoutRequestId = payload.extractCheckoutRequestId();
        if (checkoutRequestId == null || checkoutRequestId.isBlank()) {
            log.info("Ignored webhook: missing checkoutRequestId");
            return;
        }

        SubscriptionInvoice invoice = invoiceRepository.findByCheckoutRequestId(checkoutRequestId).orElse(null);
        if (invoice == null) {
            log.info("Ignored webhook: unknown checkoutRequestId {}", checkoutRequestId);
            return;
        }

        if ("PAID".equals(invoice.getStatus())) {
            return; // Idempotent
        }

        if (payload.extractResultCode() != 0) {
            log.info("Webhook result code non-zero for checkoutRequestId {}", checkoutRequestId);
            boolean queryConfirmed = paymentGateway.queryStkStatus(checkoutRequestId);
            if (queryConfirmed) {
                String receipt = payload.extractReceiptNumber() != null ? payload.extractReceiptNumber() : "RCP-" + UUID.randomUUID().toString().substring(0, 8);
                activationService.activateSubscriptionAtomic(invoice.getId(), receipt);
            } else {
                activationService.markInvoiceFailed(invoice.getId());
            }
            return;
        }

        BigDecimal amount = payload.extractAmount();
        String receiptNumber = payload.extractReceiptNumber();

        if (amount == null || receiptNumber == null || receiptNumber.isBlank()) {
            log.warn("Ignored webhook: missing amount or receipt number for checkoutRequestId {}", checkoutRequestId);
            return;
        }

        if (amount.compareTo(invoice.getAmount()) != 0) {
            log.warn("Ignored webhook: amount mismatch for checkoutRequestId {}", checkoutRequestId);
            return;
        }

        // Perform independent server-to-server STK Push Query API check OUTSIDE DB transaction
        boolean queryConfirmed = paymentGateway.queryStkStatus(checkoutRequestId);
        if (!queryConfirmed) {
            log.warn("Ignored webhook: STK Push Query API did not confirm transaction {}", checkoutRequestId);
            return;
        }

        // Execute DB activation in a short, atomic transaction with Pessimistic Write Lock
        activationService.activateSubscriptionAtomic(invoice.getId(), receiptNumber);
    }
}
