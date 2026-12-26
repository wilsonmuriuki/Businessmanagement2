package com.example.dukapos.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "businesses")
public class Business {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(name = "business_type", nullable = false)
    private String businessType;

    @Column(nullable = false)
    private String location;

    @Column(name = "contact_phone", nullable = false)
    private String contactPhone;

    @Column(name = "currency_code", nullable = false)
    private String currencyCode = "KES";

    @Column(name = "till_number")
    private String tillNumber;

    @Column(name = "mpesa_store_number", unique = true)
    private String mpesaStoreNumber;

    @Column(name = "mpesa_till_number")
    private String mpesaTillNumber;

    @Column(name = "mpesa_c2b_status", nullable = false)
    private String mpesaC2bStatus = "NOT_CONFIGURED";

    @Column(name = "created_by_user_id", nullable = false)
    private UUID createdByUserId;

    @Column(name = "billing_exempt", nullable = false)
    private boolean billingExempt = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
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
    public String getMpesaStoreNumber() { return mpesaStoreNumber; }
    public void setMpesaStoreNumber(String mpesaStoreNumber) { this.mpesaStoreNumber = mpesaStoreNumber; }
    public String getMpesaTillNumber() { return mpesaTillNumber; }
    public void setMpesaTillNumber(String mpesaTillNumber) { this.mpesaTillNumber = mpesaTillNumber; }
    public String getMpesaC2bStatus() { return mpesaC2bStatus; }
    public void setMpesaC2bStatus(String mpesaC2bStatus) { this.mpesaC2bStatus = mpesaC2bStatus; }
    public UUID getCreatedByUserId() { return createdByUserId; }
    public void setCreatedByUserId(UUID createdByUserId) { this.createdByUserId = createdByUserId; }
    public boolean isBillingExempt() { return billingExempt; }
    public void setBillingExempt(boolean billingExempt) { this.billingExempt = billingExempt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
