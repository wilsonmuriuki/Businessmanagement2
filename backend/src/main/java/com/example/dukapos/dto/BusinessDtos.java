package com.example.dukapos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class BusinessDtos {
    public static class CreateBusinessRequest {
        @NotBlank private String name;
        @NotBlank private String businessType;
        @NotBlank private String location;
        @NotBlank private String contactPhone;
        private String currencyCode = "KES";
        private String tillNumber;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getBusinessType() { return businessType; }
        public void setBusinessType(String businessType) { this.businessType = businessType; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getContactPhone() { return contactPhone; }
        public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
        public String getTillNumber() { return tillNumber; }
        public void setTillNumber(String tillNumber) { this.tillNumber = tillNumber; }
    }

    public static class UpdateBusinessRequest {
        private String name;
        private String businessType;
        private String location;
        private String contactPhone;
        private String currencyCode;
        private String tillNumber;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getBusinessType() { return businessType; }
        public void setBusinessType(String businessType) { this.businessType = businessType; }
        public String getLocation() { return location; }
        public void setLocation(String location) { this.location = location; }
        public String getContactPhone() { return contactPhone; }
        public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
        public String getTillNumber() { return tillNumber; }
        public void setTillNumber(String tillNumber) { this.tillNumber = tillNumber; }
    }

    public static class MpesaSettingsRequest {
        @NotBlank
        @Pattern(regexp = "^\\d{5,10}$", message = "Store number must be digits only, 5 to 10 characters")
        private String mpesaStoreNumber;

        @NotBlank
        @Pattern(regexp = "^\\d{5,10}$", message = "Till number must be digits only, 5 to 10 characters")
        private String mpesaTillNumber;

        public String getMpesaStoreNumber() { return mpesaStoreNumber; }
        public void setMpesaStoreNumber(String mpesaStoreNumber) { this.mpesaStoreNumber = mpesaStoreNumber; }
        public String getMpesaTillNumber() { return mpesaTillNumber; }
        public void setMpesaTillNumber(String mpesaTillNumber) { this.mpesaTillNumber = mpesaTillNumber; }
    }

    public static class SubscriptionSummary {
        private UUID id;
        private String planCode;
        private String status;
        private BigDecimal monthlyAmount;
        private String currencyCode;
        private Instant trialEndsAt;
        private Instant currentPeriodEnd;

        public SubscriptionSummary(UUID id, String planCode, String status, BigDecimal monthlyAmount, String currencyCode, Instant trialEndsAt, Instant currentPeriodEnd) {
            this.id = id;
            this.planCode = planCode;
            this.status = status;
            this.monthlyAmount = monthlyAmount;
            this.currencyCode = currencyCode;
            this.trialEndsAt = trialEndsAt;
            this.currentPeriodEnd = currentPeriodEnd;
        }

        public UUID getId() { return id; }
        public String getPlanCode() { return planCode; }
        public String getStatus() { return status; }
        public BigDecimal getMonthlyAmount() { return monthlyAmount; }
        public String getCurrencyCode() { return currencyCode; }
        public Instant getTrialEndsAt() { return trialEndsAt; }
        public Instant getCurrentPeriodEnd() { return currentPeriodEnd; }
    }

    public static class BusinessDetailResponse {
        private UUID id;
        private String name;
        private String businessType;
        private String location;
        private String contactPhone;
        private String currencyCode;
        private String tillNumber;
        private String mpesaStoreNumber;
        private String mpesaTillNumber;
        private String mpesaC2bStatus;
        private String role;
        private SubscriptionSummary subscription;

        public BusinessDetailResponse(UUID id, String name, String businessType, String location, String contactPhone, String currencyCode, String tillNumber, String mpesaStoreNumber, String mpesaTillNumber, String mpesaC2bStatus, String role, SubscriptionSummary subscription) {
            this.id = id;
            this.name = name;
            this.businessType = businessType;
            this.location = location;
            this.contactPhone = contactPhone;
            this.currencyCode = currencyCode;
            this.tillNumber = tillNumber;
            this.mpesaStoreNumber = mpesaStoreNumber;
            this.mpesaTillNumber = mpesaTillNumber;
            this.mpesaC2bStatus = mpesaC2bStatus;
            this.role = role;
            this.subscription = subscription;
        }

        public UUID getId() { return id; }
        public String getName() { return name; }
        public String getBusinessType() { return businessType; }
        public String getLocation() { return location; }
        public String getContactPhone() { return contactPhone; }
        public String getCurrencyCode() { return currencyCode; }
        public String getTillNumber() { return tillNumber; }
        public String getMpesaStoreNumber() { return mpesaStoreNumber; }
        public String getMpesaTillNumber() { return mpesaTillNumber; }
        public String getMpesaC2bStatus() { return mpesaC2bStatus; }
        public String getRole() { return role; }
        public SubscriptionSummary getSubscription() { return subscription; }
    }
}
