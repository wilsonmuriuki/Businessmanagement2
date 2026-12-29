package com.example.dukapos.dto;

import java.math.BigDecimal;
import java.util.List;

public class DashboardDto {
    private long weeklySalesCount;
    private BigDecimal weeklyRevenue;
    private BigDecimal weeklyGrossProfit; // null for employees
    private BigDecimal inventoryValuation; // null for employees
    private List<ProductSummaryDto> lowStockProducts;
    private List<ProductSummaryDto> bestSellingProducts;
    private List<ProductSummaryDto> slowMovingProducts;
    private List<TransactionSummaryDto> recentTransactions;
    private List<String> alerts;

    public DashboardDto(long weeklySalesCount, BigDecimal weeklyRevenue, BigDecimal weeklyGrossProfit, BigDecimal inventoryValuation, List<ProductSummaryDto> lowStockProducts, List<ProductSummaryDto> bestSellingProducts, List<ProductSummaryDto> slowMovingProducts, List<TransactionSummaryDto> recentTransactions, List<String> alerts) {
        this.weeklySalesCount = weeklySalesCount;
        this.weeklyRevenue = weeklyRevenue;
        this.weeklyGrossProfit = weeklyGrossProfit;
        this.inventoryValuation = inventoryValuation;
        this.lowStockProducts = lowStockProducts;
        this.bestSellingProducts = bestSellingProducts;
        this.slowMovingProducts = slowMovingProducts;
        this.recentTransactions = recentTransactions;
        this.alerts = alerts;
    }

    public long getWeeklySalesCount() { return weeklySalesCount; }
    public BigDecimal getWeeklyRevenue() { return weeklyRevenue; }
    public BigDecimal getWeeklyGrossProfit() { return weeklyGrossProfit; }
    public BigDecimal getInventoryValuation() { return inventoryValuation; }
    public List<ProductSummaryDto> getLowStockProducts() { return lowStockProducts; }
    public List<ProductSummaryDto> getBestSellingProducts() { return bestSellingProducts; }
    public List<ProductSummaryDto> getSlowMovingProducts() { return slowMovingProducts; }
    public List<TransactionSummaryDto> getRecentTransactions() { return recentTransactions; }
    public List<String> getAlerts() { return alerts; }

    public static class ProductSummaryDto {
        private String id;
        private String name;
        private BigDecimal quantity;
        private String unit;
        private BigDecimal price;

        public ProductSummaryDto(String id, String name, BigDecimal quantity, String unit, BigDecimal price) {
            this.id = id;
            this.name = name;
            this.quantity = quantity;
            this.unit = unit;
            this.price = price;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public BigDecimal getQuantity() { return quantity; }
        public String getUnit() { return unit; }
        public BigDecimal getPrice() { return price; }
    }

    public static class TransactionSummaryDto {
        private String id;
        private String receiptNumber;
        private BigDecimal totalAmount;
        private String createdAt;
        private List<String> mpesaCodes;

        public TransactionSummaryDto(String id, String receiptNumber, BigDecimal totalAmount, String createdAt, List<String> mpesaCodes) {
            this.id = id;
            this.receiptNumber = receiptNumber;
            this.totalAmount = totalAmount;
            this.createdAt = createdAt;
            this.mpesaCodes = mpesaCodes;
        }

        public String getId() { return id; }
        public String getReceiptNumber() { return receiptNumber; }
        public BigDecimal getTotalAmount() { return totalAmount; }
        public String getCreatedAt() { return createdAt; }
        public List<String> getMpesaCodes() { return mpesaCodes; }
    }
}
