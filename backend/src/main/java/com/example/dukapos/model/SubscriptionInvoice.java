package com.example.dukapos.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscription_invoices")
public class SubscriptionInvoice {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "business_id", nullable = false)
    private UUID businessId;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(nullable = false)
    private BigDecimal amount = new BigDecimal("300.00");

    @Column(name = "currency_code", nullable = false)
    private String currencyCode = "KES";

    @Column(name = "billing_period_start", nullable = false)
    private Instant billingPeriodStart;

    @Column(name = "billing_period_end", nullable = false)
    private Instant billingPeriodEnd;

    @Column(nullable = false)
    private String status = "PENDING"; // PENDING | PAID | FAILED | CANCELLED

    @Column(name = "payment_provider", nullable = false)
    private String paymentProvider = "MPESA";

    @Column(name = "checkout_request_id")
    private String checkoutRequestId;

    @Column(name = "provider_receipt_number", unique = true)
    private String providerReceiptNumber;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBusinessId() { return businessId; }
    public void setBusinessId(UUID businessId) { this.businessId = businessId; }
    public UUID getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(UUID subscriptionId) { this.subscriptionId = subscriptionId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Instant getBillingPeriodStart() { return billingPeriodStart; }
    public void setBillingPeriodStart(Instant billingPeriodStart) { this.billingPeriodStart = billingPeriodStart; }
    public Instant getBillingPeriodEnd() { return billingPeriodEnd; }
    public void setBillingPeriodEnd(Instant billingPeriodEnd) { this.billingPeriodEnd = billingPeriodEnd; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPaymentProvider() { return paymentProvider; }
    public void setPaymentProvider(String paymentProvider) { this.paymentProvider = paymentProvider; }
    public String getCheckoutRequestId() { return checkoutRequestId; }
    public void setCheckoutRequestId(String checkoutRequestId) { this.checkoutRequestId = checkoutRequestId; }
    public String getProviderReceiptNumber() { return providerReceiptNumber; }
    public void setProviderReceiptNumber(String providerReceiptNumber) { this.providerReceiptNumber = providerReceiptNumber; }
    public Instant getPaidAt() { return paidAt; }
    public void setPaidAt(Instant paidAt) { this.paidAt = paidAt; }
    public Instant getCreatedAt() { return createdAt; }
}
