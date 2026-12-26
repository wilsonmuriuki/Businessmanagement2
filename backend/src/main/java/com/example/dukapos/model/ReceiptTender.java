package com.example.dukapos.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "receipt_tenders", indexes = {
        @Index(name = "idx_tender_sale_id", columnList = "sale_id"),
        @Index(name = "idx_tender_mpesa_code", columnList = "mpesa_receipt_code")
})
public class ReceiptTender {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    @JsonIgnore
    private Sale sale;

    @Column(name = "business_id", nullable = false)
    private UUID businessId;

    @Column(name = "tender_type", nullable = false)
    private String tenderType = "CASH";

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "mpesa_receipt_code")
    private String mpesaReceiptCode;

    @Column(name = "sender_name")
    private String senderName;

    @Column(name = "mpesa_timestamp")
    private Instant mpesaTimestamp;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Sale getSale() { return sale; }
    public void setSale(Sale sale) { this.sale = sale; }
    public UUID getBusinessId() { return businessId; }
    public void setBusinessId(UUID businessId) { this.businessId = businessId; }
    public String getTenderType() { return tenderType; }
    public void setTenderType(String tenderType) { this.tenderType = tenderType; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getMpesaReceiptCode() { return mpesaReceiptCode; }
    public void setMpesaReceiptCode(String mpesaReceiptCode) { this.mpesaReceiptCode = mpesaReceiptCode; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public Instant getMpesaTimestamp() { return mpesaTimestamp; }
    public void setMpesaTimestamp(Instant mpesaTimestamp) { this.mpesaTimestamp = mpesaTimestamp; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
