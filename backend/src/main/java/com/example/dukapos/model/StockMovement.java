package com.example.dukapos.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_movements")
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "business_id", nullable = false)
    private UUID businessId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "movement_type", nullable = false)
    private String movementType;

    @Column(name = "input_quantity", nullable = false)
    private BigDecimal inputQuantity;

    @Column(name = "input_unit", nullable = false)
    private String inputUnit;

    @Column(name = "base_quantity_delta", nullable = false)
    private BigDecimal baseQuantityDelta;

    @Column(name = "previous_stock", nullable = false)
    private BigDecimal previousStock;

    @Column(name = "resulting_stock", nullable = false)
    private BigDecimal resultingStock;

    @Column(name = "unit_cost")
    private BigDecimal unitCost;

    @Column(name = "reference_type")
    private String referenceType;

    @Column(name = "reference_id")
    private UUID referenceId;

    private String reason;

    @Column(name = "actor_user_id", nullable = false)
    private UUID actorUserId;

    @Column(name = "client_operation_id")
    private UUID clientOperationId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt = Instant.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBusinessId() { return businessId; }
    public void setBusinessId(UUID businessId) { this.businessId = businessId; }
    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public String getMovementType() { return movementType; }
    public void setMovementType(String movementType) { this.movementType = movementType; }
    public BigDecimal getInputQuantity() { return inputQuantity; }
    public void setInputQuantity(BigDecimal inputQuantity) { this.inputQuantity = inputQuantity; }
    public String getInputUnit() { return inputUnit; }
    public void setInputUnit(String inputUnit) { this.inputUnit = inputUnit; }
    public BigDecimal getBaseQuantityDelta() { return baseQuantityDelta; }
    public void setBaseQuantityDelta(BigDecimal baseQuantityDelta) { this.baseQuantityDelta = baseQuantityDelta; }
    public BigDecimal getPreviousStock() { return previousStock; }
    public void setPreviousStock(BigDecimal previousStock) { this.previousStock = previousStock; }
    public BigDecimal getResultingStock() { return resultingStock; }
    public void setResultingStock(BigDecimal resultingStock) { this.resultingStock = resultingStock; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public String getReferenceType() { return referenceType; }
    public void setReferenceType(String referenceType) { this.referenceType = referenceType; }
    public UUID getReferenceId() { return referenceId; }
    public void setReferenceId(UUID referenceId) { this.referenceId = referenceId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public UUID getActorUserId() { return actorUserId; }
    public void setActorUserId(UUID actorUserId) { this.actorUserId = actorUserId; }
    public UUID getClientOperationId() { return clientOperationId; }
    public void setClientOperationId(UUID clientOperationId) { this.clientOperationId = clientOperationId; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
