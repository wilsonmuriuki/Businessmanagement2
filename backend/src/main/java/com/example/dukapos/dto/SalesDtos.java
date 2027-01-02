package com.example.dukapos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class SalesDtos {
    public static class SaleItemRequest {
        @NotNull private UUID productId;
        @NotNull @Positive private BigDecimal quantity;
        @NotBlank private String unit;
        @PositiveOrZero private BigDecimal lineDiscount = BigDecimal.ZERO;

        public UUID getProductId() { return productId; }
        public void setProductId(UUID productId) { this.productId = productId; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
        public String getUnit() { return unit; }
        public void setUnit(String unit) { this.unit = unit; }
        public BigDecimal getLineDiscount() { return lineDiscount; }
        public void setLineDiscount(BigDecimal lineDiscount) { this.lineDiscount = lineDiscount; }
    }

    public static class TenderRequest {
        private String tenderType = "CASH";
        @NotNull @PositiveOrZero private BigDecimal amount;
        private String mpesaReceiptCode;
        private String senderName;
        private Instant mpesaTimestamp;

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
    }

    public static class TenderResponse {
        private UUID id;
        private UUID saleId;
        private UUID businessId;
        private String tenderType;
        private BigDecimal amount;
        private String mpesaReceiptCode;
        private String senderName;
        private Instant mpesaTimestamp;
        private Instant createdAt;

        public TenderResponse(UUID id, UUID saleId, UUID businessId, String tenderType, BigDecimal amount, String mpesaReceiptCode, String senderName, Instant mpesaTimestamp, Instant createdAt) {
            this.id = id;
            this.saleId = saleId;
            this.businessId = businessId;
            this.tenderType = tenderType;
            this.amount = amount;
            this.mpesaReceiptCode = mpesaReceiptCode;
            this.senderName = senderName;
            this.mpesaTimestamp = mpesaTimestamp;
            this.createdAt = createdAt;
        }

        public UUID getId() { return id; }
        public UUID getSaleId() { return saleId; }
        public UUID getBusinessId() { return businessId; }
        public String getTenderType() { return tenderType; }
        public BigDecimal getAmount() { return amount; }
        public String getMpesaReceiptCode() { return mpesaReceiptCode; }
        public String getSenderName() { return senderName; }
        public Instant getMpesaTimestamp() { return mpesaTimestamp; }
        public Instant getCreatedAt() { return createdAt; }
    }

    public static class CompleteSaleRequest {
        private UUID id;
        private String receiptNumber;
        private Instant soldAt;
        @NotEmpty private List<SaleItemRequest> items;
        @PositiveOrZero private BigDecimal discountAmount = BigDecimal.ZERO;
        private String paymentMethod = "CASH";
        private String notes;
        private UUID clientOperationId;
        private List<TenderRequest> tenders;
        private String mpesaReceiptCode;
        private String senderName;
        private Instant mpesaTimestamp;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public String getReceiptNumber() { return receiptNumber; }
        public void setReceiptNumber(String receiptNumber) { this.receiptNumber = receiptNumber; }
        public Instant getSoldAt() { return soldAt; }
        public void setSoldAt(Instant soldAt) { this.soldAt = soldAt; }
        public List<SaleItemRequest> getItems() { return items; }
        public void setItems(List<SaleItemRequest> items) { this.items = items; }
        public BigDecimal getDiscountAmount() { return discountAmount; }
        public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
        public String getPaymentMethod() { return paymentMethod; }
        public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
        public String getNotes() { return notes; }
        public void setNotes(String notes) { this.notes = notes; }
        public UUID getClientOperationId() { return clientOperationId; }
        public void setClientOperationId(UUID clientOperationId) { this.clientOperationId = clientOperationId; }
        public List<TenderRequest> getTenders() { return tenders; }
        public void setTenders(List<TenderRequest> tenders) { this.tenders = tenders; }
        public String getMpesaReceiptCode() { return mpesaReceiptCode; }
        public void setMpesaReceiptCode(String mpesaReceiptCode) { this.mpesaReceiptCode = mpesaReceiptCode; }
        public String getSenderName() { return senderName; }
        public void setSenderName(String senderName) { this.senderName = senderName; }
        public Instant getMpesaTimestamp() { return mpesaTimestamp; }
        public void setMpesaTimestamp(Instant mpesaTimestamp) { this.mpesaTimestamp = mpesaTimestamp; }
    }

    public static class SaleItemResponse {
        private UUID id;
        private UUID productId;
        private String productNameSnapshot;
        private String baseUnitSnapshot;
        private BigDecimal inputQuantity;
        private String inputUnit;
        private BigDecimal baseQuantity;
        private BigDecimal unitSellingPrice;
        private BigDecimal unitPurchaseCost; // null for employee
        private BigDecimal lineDiscount;
        private BigDecimal lineTotal;
        private BigDecimal lineCost; // null for employee
        private BigDecimal lineProfit; // null for employee

        public SaleItemResponse(UUID id, UUID productId, String productNameSnapshot, String baseUnitSnapshot, BigDecimal inputQuantity, String inputUnit, BigDecimal baseQuantity, BigDecimal unitSellingPrice, BigDecimal unitPurchaseCost, BigDecimal lineDiscount, BigDecimal lineTotal, BigDecimal lineCost, BigDecimal lineProfit) {
            this.id = id;
            this.productId = productId;
            this.productNameSnapshot = productNameSnapshot;
            this.baseUnitSnapshot = baseUnitSnapshot;
            this.inputQuantity = inputQuantity;
            this.inputUnit = inputUnit;
            this.baseQuantity = baseQuantity;
            this.unitSellingPrice = unitSellingPrice;
            this.unitPurchaseCost = unitPurchaseCost;
            this.lineDiscount = lineDiscount;
            this.lineTotal = lineTotal;
            this.lineCost = lineCost;
            this.lineProfit = lineProfit;
        }

        public UUID getId() { return id; }
        public UUID getProductId() { return productId; }
        public String getProductNameSnapshot() { return productNameSnapshot; }
        public String getBaseUnitSnapshot() { return baseUnitSnapshot; }
        public BigDecimal getInputQuantity() { return inputQuantity; }
        public String getInputUnit() { return inputUnit; }
        public BigDecimal getBaseQuantity() { return baseQuantity; }
        public BigDecimal getUnitSellingPrice() { return unitSellingPrice; }
        public BigDecimal getUnitPurchaseCost() { return unitPurchaseCost; }
        public BigDecimal getLineDiscount() { return lineDiscount; }
        public BigDecimal getLineTotal() { return lineTotal; }
        public BigDecimal getLineCost() { return lineCost; }
        public BigDecimal getLineProfit() { return lineProfit; }
    }

    public static class SaleResponse {
        private UUID id;
        private UUID businessId;
        private String receiptNumber;
        private UUID recordedByUserId;
        private BigDecimal subtotalAmount;
        private BigDecimal discountAmount;
        private BigDecimal totalAmount;
        private BigDecimal totalCost; // null for employee
        private BigDecimal grossProfit; // null for employee
        private String paymentMethod;
        private BigDecimal paidTotal;
        private String status;
        private String notes;
        private Instant soldAt;
        private List<SaleItemResponse> items;
        private List<TenderResponse> tenders;
        private List<String> lowOrNegativeStockWarnings;

        public SaleResponse(UUID id, UUID businessId, String receiptNumber, UUID recordedByUserId, BigDecimal subtotalAmount, BigDecimal discountAmount, BigDecimal totalAmount, BigDecimal totalCost, BigDecimal grossProfit, String paymentMethod, BigDecimal paidTotal, String status, String notes, Instant soldAt, List<SaleItemResponse> items, List<TenderResponse> tenders, List<String> lowOrNegativeStockWarnings) {
            this.id = id;
            this.businessId = businessId;
            this.receiptNumber = receiptNumber;
            this.recordedByUserId = recordedByUserId;
            this.subtotalAmount = subtotalAmount;
            this.discountAmount = discountAmount;
            this.totalAmount = totalAmount;
            this.totalCost = totalCost;
            this.grossProfit = grossProfit;
            this.paymentMethod = paymentMethod;
            this.paidTotal = paidTotal;
            this.status = status;
            this.notes = notes;
            this.soldAt = soldAt;
            this.items = items;
            this.tenders = tenders;
            this.lowOrNegativeStockWarnings = lowOrNegativeStockWarnings;
        }

        public UUID getId() { return id; }
        public UUID getBusinessId() { return businessId; }
        public String getReceiptNumber() { return receiptNumber; }
        public UUID getRecordedByUserId() { return recordedByUserId; }
        public BigDecimal getSubtotalAmount() { return subtotalAmount; }
        public BigDecimal getDiscountAmount() { return discountAmount; }
        public BigDecimal getTotalAmount() { return totalAmount; }
        public BigDecimal getTotalCost() { return totalCost; }
        public BigDecimal getGrossProfit() { return grossProfit; }
        public String getPaymentMethod() { return paymentMethod; }
        public BigDecimal getPaidTotal() { return paidTotal; }
        public String getStatus() { return status; }
        public String getNotes() { return notes; }
        public Instant getSoldAt() { return soldAt; }
        public List<SaleItemResponse> getItems() { return items; }
        public List<TenderResponse> getTenders() { return tenders; }
        public List<String> getLowOrNegativeStockWarnings() { return lowOrNegativeStockWarnings; }
    }
}
