package com.example.dukapos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class InventoryDtos {
    public static class CreateMovementRequest {
        @NotNull private UUID productId;
        @NotBlank private String movementType; // STOCK_IN, ADJUSTMENT_UP, ADJUSTMENT_DOWN, DAMAGED, EXPIRED, MISSING
        @NotNull @Positive private BigDecimal quantity;
        @NotBlank private String unit;
        private BigDecimal unitPurchaseCost;
        private String reason;
        private UUID clientOperationId;

        public UUID getProductId() { return productId; }
        public void setProductId(UUID productId) { this.productId = productId; }
        public String getMovementType() { return movementType; }
        public void setMovementType(String movementType) { this.movementType = movementType; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
        public BigDecimal getUnitPurchaseCost() { return unitPurchaseCost; }
        public void setUnitPurchaseCost(BigDecimal unitPurchaseCost) { this.unitPurchaseCost = unitPurchaseCost; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        public UUID getClientOperationId() { return clientOperationId; }
        public void setClientOperationId(UUID clientOperationId) { this.clientOperationId = clientOperationId; }
    }

    public static class CreateStockCountRequest {
        @NotNull private UUID productId;
        @NotNull @PositiveOrZero private BigDecimal countedQuantity;
        @NotBlank private String unit;
        private String reason;
        private UUID clientOperationId;

        public UUID getProductId() { return productId; }
        public void setProductId(UUID productId) { this.productId = productId; }
        public BigDecimal getCountedQuantity() { return countedQuantity; }
        public void setCountedQuantity(BigDecimal countedQuantity) { this.countedQuantity = countedQuantity; }
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
        public UUID getClientOperationId() { return clientOperationId; }
        public void setClientOperationId(UUID clientOperationId) { this.clientOperationId = clientOperationId; }
    }

    public static class StockMovementResponse {
        private UUID id;
        private UUID businessId;
        private UUID productId;
        private String productName;
        private String movementType;
        private BigDecimal inputQuantity;
        private String inputUnit;
        private BigDecimal baseQuantityDelta;
        private BigDecimal previousStock;
        private BigDecimal resultingStock;
        private BigDecimal unitCost; // null for employee
        private String reason;
        private String actorName;
        private Instant occurredAt;

        public StockMovementResponse(UUID id, UUID businessId, UUID productId, String productName, String movementType, BigDecimal inputQuantity, String inputUnit, BigDecimal baseQuantityDelta, BigDecimal previousStock, BigDecimal resultingStock, BigDecimal unitCost, String reason, String actorName, Instant occurredAt) {
            this.id = id;
            this.businessId = businessId;
            this.productId = productId;
            this.productName = productName;
            this.movementType = movementType;
            this.inputQuantity = inputQuantity;
            this.inputUnit = inputUnit;
            this.baseQuantityDelta = baseQuantityDelta;
            this.previousStock = previousStock;
            this.resultingStock = resultingStock;
            this.unitCost = unitCost;
            this.reason = reason;
            this.actorName = actorName;
            this.occurredAt = occurredAt;
        }

        public UUID getId() { return id; }
        public UUID getBusinessId() { return businessId; }
        public UUID getProductId() { return productId; }
        public String getProductName() { return productName; }
        public String getMovementType() { return movementType; }
        public BigDecimal getInputQuantity() { return inputQuantity; }
        public String getInputUnit() { return inputUnit; }
        public BigDecimal getBaseQuantityDelta() { return baseQuantityDelta; }
        public BigDecimal getPreviousStock() { return previousStock; }
        public BigDecimal getResultingStock() { return resultingStock; }
        public BigDecimal getUnitCost() { return unitCost; }
        public String getReason() { return reason; }
        public String getActorName() { return actorName; }
        public Instant getOccurredAt() { return occurredAt; }
    }

    public static class InventorySummaryResponse {
        private long totalSkuCount;
        private long lowStockCount;
        private long negativeStockCount;
        private BigDecimal totalValuation; // null for employee

        public InventorySummaryResponse(long totalSkuCount, long lowStockCount, long negativeStockCount, BigDecimal totalValuation) {
            this.totalSkuCount = totalSkuCount;
            this.lowStockCount = lowStockCount;
            this.negativeStockCount = negativeStockCount;
            this.totalValuation = totalValuation;
        }

        public long getTotalSkuCount() { return totalSkuCount; }
        public long getLowStockCount() { return lowStockCount; }
        public long getNegativeStockCount() { return negativeStockCount; }
        public BigDecimal getTotalValuation() { return totalValuation; }
    }
}
