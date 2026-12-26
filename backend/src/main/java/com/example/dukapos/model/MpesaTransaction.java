package com.example.dukapos.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mpesa_transactions", indexes = {
        @Index(name = "idx_mpesa_tx_receipt_num", columnList = "mpesa_receipt_number", unique = true),
        @Index(name = "idx_mpesa_tx_business_status", columnList = "business_id, status")
})
public class MpesaTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "business_id")
    private UUID businessId;

    @Column(name = "mpesa_receipt_number", nullable = false, unique = true)
    private String mpesaReceiptNumber;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "sender_name")
    private String senderName;

    @Column(name = "msisdn_masked")
    private String msisdnMasked;

    @Column(name = "mpesa_timestamp", nullable = false)
    private Instant mpesaTimestamp = Instant.now();

    @Column(name = "status", nullable = false)
    private String status = "UNMATCHED";

    @Column(name = "matched_receipt_id")
    private UUID matchedReceiptId;

    @Column(name = "till_number")
    private String tillNumber;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBusinessId() { return businessId; }
    public void setBusinessId(UUID businessId) { this.businessId = businessId; }
    public String getMpesaReceiptNumber() { return mpesaReceiptNumber; }
    public void setMpesaReceiptNumber(String mpesaReceiptNumber) { this.mpesaReceiptNumber = mpesaReceiptNumber; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getMsisdnMasked() { return msisdnMasked; }
    public void setMsisdnMasked(String msisdnMasked) { this.msisdnMasked = msisdnMasked; }
    public Instant getMpesaTimestamp() { return mpesaTimestamp; }
    public void setMpesaTimestamp(Instant mpesaTimestamp) { this.mpesaTimestamp = mpesaTimestamp; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getMatchedReceiptId() { return matchedReceiptId; }
    public void setMatchedReceiptId(UUID matchedReceiptId) { this.matchedReceiptId = matchedReceiptId; }
    public String getTillNumber() { return tillNumber; }
    public void setTillNumber(String tillNumber) { this.tillNumber = tillNumber; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
