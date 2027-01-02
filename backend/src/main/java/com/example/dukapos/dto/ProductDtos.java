package com.example.dukapos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class ProductDtos {
    public static class CreateProductRequest {
        private UUID id;
        private UUID clientOperationId;
        @NotBlank private String name;
        @NotBlank private String category;
        private String barcode;
        private String baseUnit = "UNIT";
        @NotNull @PositiveOrZero private BigDecimal sellingPrice;
        private BigDecimal purchaseCost;
        @PositiveOrZero private BigDecimal initialStock = BigDecimal.ZERO;
        @PositiveOrZero private BigDecimal minStockThreshold = BigDecimal.ZERO;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public UUID getClientOperationId() { return clientOperationId; }
        public void setClientOperationId(UUID clientOperationId) { this.clientOperationId = clientOperationId; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getBarcode() { return barcode; }
        public void setBarcode(String barcode) { this.barcode = barcode; }
        public String getBaseUnit() { return baseUnit; }
        public void setBaseUnit(String baseUnit) { this.baseUnit = baseUnit; }
        public BigDecimal getSellingPrice() { return sellingPrice; }
        public void setSellingPrice(BigDecimal sellingPrice) { this.sellingPrice = sellingPrice; }
        public BigDecimal getPurchaseCost() { return purchaseCost; }
        public void setPurchaseCost(BigDecimal purchaseCost) { this.purchaseCost = purchaseCost; }
        public BigDecimal getInitialStock() { return initialStock; }
        public void setInitialStock(BigDecimal initialStock) { this.initialStock = initialStock; }
        public BigDecimal getMinStockThreshold() { return minStockThreshold; }
        public void setMinStockThreshold(BigDecimal minStockThreshold) { this.minStockThreshold = minStockThreshold; }
    }

    public static class UpdateProductRequest {
        private String name;
        private String category;
        private String barcode;
        private String baseUnit;
        private BigDecimal sellingPrice;
        private BigDecimal purchaseCost;
        private BigDecimal minStockThreshold;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getBarcode() { return barcode; }
        public void setBarcode(String barcode) { this.barcode = barcode; }
        public String getBaseUnit() { return baseUnit; }
        public void setBaseUnit(String baseUnit) { this.baseUnit = baseUnit; }
        public BigDecimal getSellingPrice() { return sellingPrice; }
        public void setSellingPrice(BigDecimal sellingPrice) { this.sellingPrice = sellingPrice; }
        public BigDecimal getPurchaseCost() { return purchaseCost; }
        public void setPurchaseCost(BigDecimal purchaseCost) { this.purchaseCost = purchaseCost; }
        public BigDecimal getMinStockThreshold() { return minStockThreshold; }
        public void setMinStockThreshold(BigDecimal minStockThreshold) { this.minStockThreshold = minStockThreshold; }
    }

    public static class ProductResponse {
        private UUID id;
        private UUID businessId;
        private String name;
        private String category;
        private String barcode;
        private String baseUnit;
        private BigDecimal sellingPrice;
        private BigDecimal purchaseCost; // null for employee
        private BigDecimal currentStock;
        private BigDecimal minStockThreshold;
        private boolean isArchived;
        private Instant createdAt;
        private Instant updatedAt;

        public ProductResponse(UUID id, UUID businessId, String name, String category, String barcode, String baseUnit, BigDecimal sellingPrice, BigDecimal purchaseCost, BigDecimal currentStock, BigDecimal minStockThreshold, boolean isArchived, Instant createdAt, Instant updatedAt) {
            this.id = id;
            this.businessId = businessId;
            this.name = name;
            this.category = category;
            this.barcode = barcode;
            this.baseUnit = baseUnit;
            this.sellingPrice = sellingPrice;
            this.purchaseCost = purchaseCost;
            this.currentStock = currentStock;
            this.minStockThreshold = minStockThreshold;
            this.isArchived = isArchived;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }

        public UUID getId() { return id; }
        public UUID getBusinessId() { return businessId; }
        public String getName() { return name; }
        public String getCategory() { return category; }
        public String getBarcode() { return barcode; }
        public String getBaseUnit() { return baseUnit; }
        public BigDecimal getSellingPrice() { return sellingPrice; }
        public BigDecimal getPurchaseCost() { return purchaseCost; }
        public BigDecimal getCurrentStock() { return currentStock; }
        public BigDecimal getMinStockThreshold() { return minStockThreshold; }
        public boolean isArchived() { return isArchived; }
        public Instant getCreatedAt() { return createdAt; }
        public Instant getUpdatedAt() { return updatedAt; }
    }
}
