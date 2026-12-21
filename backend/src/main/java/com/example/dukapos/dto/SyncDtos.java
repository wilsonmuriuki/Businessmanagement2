package com.example.dukapos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SyncDtos {
    public static class SyncOperationItem {
        @NotNull private UUID operationId;
        @NotBlank private String operationType; // CREATE_SALE, RECORD_STOCK_MOVEMENT, etc.
        @NotNull private Instant occurredAt;
        private Map<String, Object> payload;

        public UUID getOperationId() { return operationId; }
        public void setOperationId(UUID operationId) { this.operationId = operationId; }
        public String getOperationType() { return operationType; }
        public void setOperationType(String operationType) { this.operationType = operationType; }
        public Instant getOccurredAt() { return occurredAt; }
        public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
        public Map<String, Object> getPayload() { return payload; }
        public void setPayload(Map<String, Object> payload) { this.payload = payload; }
    }

    public static class SyncPushRequest {
        @NotNull private List<SyncOperationItem> operations;

        public List<SyncOperationItem> getOperations() { return operations; }
        public void setOperations(List<SyncOperationItem> operations) { this.operations = operations; }
    }

    public static class SyncOperationResult {
        private UUID operationId;
        private String status; // APPLIED | DUPLICATE_REPLAY | CONFLICT | REJECTED
        private String message;
        private UUID serverEntityId;
        private List<String> warnings;

        public SyncOperationResult(UUID operationId, String status, String message, UUID serverEntityId, List<String> warnings) {
            this.operationId = operationId;
            this.status = status;
            this.message = message;
            this.serverEntityId = serverEntityId;
            this.warnings = warnings;
        }

        public UUID getOperationId() { return operationId; }
        public String getStatus() { return status; }
        public String getMessage() { return message; }
        public UUID getServerEntityId() { return serverEntityId; }
        public List<String> getWarnings() { return warnings; }
    }

    public static class SyncPullResponse {
        private List<ProductDtos.ProductResponse> products;
        private List<SalesDtos.SaleResponse> sales;
        private List<InventoryDtos.StockMovementResponse> stockMovements;
        private Instant nextSyncCursor;

        public SyncPullResponse(List<ProductDtos.ProductResponse> products, List<SalesDtos.SaleResponse> sales, List<InventoryDtos.StockMovementResponse> stockMovements, Instant nextSyncCursor) {
            this.products = products;
            this.sales = sales;
            this.stockMovements = stockMovements;
            this.nextSyncCursor = nextSyncCursor;
        }

        public List<ProductDtos.ProductResponse> getProducts() { return products; }
        public List<SalesDtos.SaleResponse> getSales() { return sales; }
        public List<InventoryDtos.StockMovementResponse> getStockMovements() { return stockMovements; }
        public Instant getNextSyncCursor() { return nextSyncCursor; }
    }
}
