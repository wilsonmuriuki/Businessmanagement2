package com.example.dukapos.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class SubscriptionDtos {
    public static class RenewSubscriptionRequest {
        private String phoneNumber;

        public String getPhoneNumber() { return phoneNumber; }
        public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    }

    public static class DarajaCallbackItem {
        @JsonProperty("Name")
        private String name;

        @JsonProperty("Value")
        private Object value;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public Object getValue() { return value; }
        public void setValue(Object value) { this.value = value; }
    }

    public static class DarajaCallbackMetadata {
        @JsonProperty("Item")
        private List<DarajaCallbackItem> item;

        public List<DarajaCallbackItem> getItem() { return item; }
        public void setItem(List<DarajaCallbackItem> item) { this.item = item; }
    }

    public static class DarajaStkCallback {
        @JsonProperty("MerchantRequestID")
        private String merchantRequestID;

        @JsonProperty("CheckoutRequestID")
        private String checkoutRequestID;

        @JsonProperty("ResultCode")
        private int resultCode;

        @JsonProperty("ResultDesc")
        private String resultDesc;

        @JsonProperty("CallbackMetadata")
        private DarajaCallbackMetadata callbackMetadata;

        public String getMerchantRequestID() { return merchantRequestID; }
        public void setMerchantRequestID(String merchantRequestID) { this.merchantRequestID = merchantRequestID; }
        public String getCheckoutRequestID() { return checkoutRequestID; }
        public void setCheckoutRequestID(String checkoutRequestID) { this.checkoutRequestID = checkoutRequestID; }
        public int getResultCode() { return resultCode; }
        public void setResultCode(int resultCode) { this.resultCode = resultCode; }
        public String getResultDesc() { return resultDesc; }
        public void setResultDesc(String resultDesc) { this.resultDesc = resultDesc; }
        public DarajaCallbackMetadata getCallbackMetadata() { return callbackMetadata; }
        public void setCallbackMetadata(DarajaCallbackMetadata callbackMetadata) { this.callbackMetadata = callbackMetadata; }
    }

    public static class MpesaWebhookPayload {
        @JsonProperty("Body")
        private DarajaStkBody body;

        public DarajaStkBody getBody() { return body; }
        public void setBody(DarajaStkBody body) { this.body = body; }

        public static class DarajaStkBody {
            @JsonProperty("stkCallback")
            private DarajaStkCallback stkCallback;

            public DarajaStkCallback getStkCallback() { return stkCallback; }
            public void setStkCallback(DarajaStkCallback stkCallback) { this.stkCallback = stkCallback; }
        }

        public String extractCheckoutRequestId() {
            if (body != null && body.getStkCallback() != null) {
                return body.getStkCallback().getCheckoutRequestID();
            }
            return null;
        }

        public int extractResultCode() {
            if (body != null && body.getStkCallback() != null) {
                return body.getStkCallback().getResultCode();
            }
            return -1;
        }

        public BigDecimal extractAmount() {
            if (body != null && body.getStkCallback() != null && body.getStkCallback().getCallbackMetadata() != null) {
                List<DarajaCallbackItem> items = body.getStkCallback().getCallbackMetadata().getItem();
                if (items != null) {
                    for (DarajaCallbackItem item : items) {
                        if ("Amount".equalsIgnoreCase(item.getName()) && item.getValue() != null) {
                            try {
                                return new BigDecimal(item.getValue().toString());
                            } catch (Exception ignored) {}
                        }
                    }
                }
            }
            return null;
        }

        public String extractReceiptNumber() {
            if (body != null && body.getStkCallback() != null && body.getStkCallback().getCallbackMetadata() != null) {
                List<DarajaCallbackItem> items = body.getStkCallback().getCallbackMetadata().getItem();
                if (items != null) {
                    for (DarajaCallbackItem item : items) {
                        if ("MpesaReceiptNumber".equalsIgnoreCase(item.getName()) && item.getValue() != null) {
                            return item.getValue().toString();
                        }
                    }
                }
            }
            return null;
        }
    }

    public static class InvoiceDto {
        private UUID id;
        private BigDecimal amount;
        private String currencyCode;
        private Instant billingPeriodStart;
        private Instant billingPeriodEnd;
        private String status;
        private String providerReceiptNumber;
        private Instant paidAt;
        private Instant createdAt;

        public InvoiceDto(UUID id, BigDecimal amount, String currencyCode, Instant billingPeriodStart, Instant billingPeriodEnd, String status, String providerReceiptNumber, Instant paidAt, Instant createdAt) {
            this.id = id;
            this.amount = amount;
            this.currencyCode = currencyCode;
            this.billingPeriodStart = billingPeriodStart;
            this.billingPeriodEnd = billingPeriodEnd;
            this.status = status;
            this.providerReceiptNumber = providerReceiptNumber;
            this.paidAt = paidAt;
            this.createdAt = createdAt;
        }

        public UUID getId() { return id; }
        public BigDecimal getAmount() { return amount; }
        public String getCurrencyCode() { return currencyCode; }
        public Instant getBillingPeriodStart() { return billingPeriodStart; }
        public Instant getBillingPeriodEnd() { return billingPeriodEnd; }
        public String getStatus() { return status; }
        public String getProviderReceiptNumber() { return providerReceiptNumber; }
        public Instant getPaidAt() { return paidAt; }
        public Instant getCreatedAt() { return createdAt; }
    }

    public static class SubscriptionStatusResponse {
        private String status;
        private BigDecimal monthlyAmount;
        private String currencyCode;
        private Instant trialEndsAt;
        private Instant currentPeriodEnd;
        private long daysRemaining;
        private boolean canWrite;
        private List<InvoiceDto> recentInvoices;

        public SubscriptionStatusResponse(String status, BigDecimal monthlyAmount, String currencyCode, Instant trialEndsAt, Instant currentPeriodEnd, long daysRemaining, boolean canWrite, List<InvoiceDto> recentInvoices) {
            this.status = status;
            this.monthlyAmount = monthlyAmount;
            this.currencyCode = currencyCode;
            this.trialEndsAt = trialEndsAt;
            this.currentPeriodEnd = currentPeriodEnd;
            this.daysRemaining = daysRemaining;
            this.canWrite = canWrite;
            this.recentInvoices = recentInvoices;
        }

        public String getStatus() { return status; }
        public BigDecimal getMonthlyAmount() { return monthlyAmount; }
        public String getCurrencyCode() { return currencyCode; }
        public Instant getTrialEndsAt() { return trialEndsAt; }
        public Instant getCurrentPeriodEnd() { return currentPeriodEnd; }
        public long getDaysRemaining() { return daysRemaining; }
        public boolean isCanWrite() { return canWrite; }
        public List<InvoiceDto> getRecentInvoices() { return recentInvoices; }
    }
}
