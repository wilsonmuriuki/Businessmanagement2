package com.example.dukapos.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class AnalyticsDtos {
    public static class SalesSeriesPoint {
        private String periodLabel;
        private Instant periodStart;
        private Instant periodEnd;
        private long salesCount;
        private BigDecimal revenue;
        private BigDecimal grossProfit; // null for employee
        private BigDecimal grossMarginPercent; // null for employee

        public SalesSeriesPoint(String periodLabel, Instant periodStart, Instant periodEnd, long salesCount, BigDecimal revenue, BigDecimal grossProfit, BigDecimal grossMarginPercent) {
            this.periodLabel = periodLabel;
            this.periodStart = periodStart;
            this.periodEnd = periodEnd;
            this.salesCount = salesCount;
            this.revenue = revenue;
            this.grossProfit = grossProfit;
            this.grossMarginPercent = grossMarginPercent;
        }

        public String getPeriodLabel() { return periodLabel; }
        public Instant getPeriodStart() { return periodStart; }
        public Instant getPeriodEnd() { return periodEnd; }
        public long getSalesCount() { return salesCount; }
        public BigDecimal getRevenue() { return revenue; }
        public BigDecimal getGrossProfit() { return grossProfit; }
        public BigDecimal getGrossMarginPercent() { return grossMarginPercent; }
    }

    public static class SalesAnalyticsResponse {
        private List<SalesSeriesPoint> points;
        private long totalSalesCount;
        private BigDecimal totalRevenue;
        private BigDecimal totalGrossProfit; // null for employee
        private BigDecimal overallGrossMarginPercent; // null for employee

        public SalesAnalyticsResponse(List<SalesSeriesPoint> points, long totalSalesCount, BigDecimal totalRevenue, BigDecimal totalGrossProfit, BigDecimal overallGrossMarginPercent) {
            this.points = points;
            this.totalSalesCount = totalSalesCount;
            this.totalRevenue = totalRevenue;
            this.totalGrossProfit = totalGrossProfit;
            this.overallGrossMarginPercent = overallGrossMarginPercent;
        }

        public List<SalesSeriesPoint> getPoints() { return points; }
        public long getTotalSalesCount() { return totalSalesCount; }
        public BigDecimal getTotalRevenue() { return totalRevenue; }
        public BigDecimal getTotalGrossProfit() { return totalGrossProfit; }
        public BigDecimal getOverallGrossMarginPercent() { return overallGrossMarginPercent; }
    }

    public static class ProductPerformanceItem {
        private UUID productId;
        private String productName;
        private String category;
        private BigDecimal quantitySold;
        private BigDecimal revenue;
        private BigDecimal totalProfit; // null for employee
        private BigDecimal marginPercent; // null for employee

        public ProductPerformanceItem(UUID productId, String productName, String category, BigDecimal quantitySold, BigDecimal revenue, BigDecimal totalProfit, BigDecimal marginPercent) {
            this.productId = productId;
            this.productName = productName;
            this.category = category;
            this.quantitySold = quantitySold;
            this.revenue = revenue;
            this.totalProfit = totalProfit;
            this.marginPercent = marginPercent;
        }

        public UUID getProductId() { return productId; }
        public String getProductName() { return productName; }
        public String getCategory() { return category; }
        public BigDecimal getQuantitySold() { return quantitySold; }
        public BigDecimal getRevenue() { return revenue; }
        public BigDecimal getTotalProfit() { return totalProfit; }
        public BigDecimal getMarginPercent() { return marginPercent; }
    }

    public static class ProductAnalyticsResponse {
        private List<ProductPerformanceItem> bestSelling;
        private List<ProductPerformanceItem> slowMoving;
        private List<ProductPerformanceItem> topRevenue;
        private List<ProductPerformanceItem> mostProfitable; // null for employee

        public ProductAnalyticsResponse(List<ProductPerformanceItem> bestSelling, List<ProductPerformanceItem> slowMoving, List<ProductPerformanceItem> topRevenue, List<ProductPerformanceItem> mostProfitable) {
            this.bestSelling = bestSelling;
            this.slowMoving = slowMoving;
            this.topRevenue = topRevenue;
            this.mostProfitable = mostProfitable;
        }

        public List<ProductPerformanceItem> getBestSelling() { return bestSelling; }
        public List<ProductPerformanceItem> getSlowMoving() { return slowMoving; }
        public List<ProductPerformanceItem> getTopRevenue() { return topRevenue; }
        public List<ProductPerformanceItem> getMostProfitable() { return mostProfitable; }
    }

    public static class RestockRecommendationItem {
        private UUID productId;
        private String productName;
        private String baseUnit;
        private BigDecimal currentStock;
        private BigDecimal minStockThreshold;
        private BigDecimal historicalSalesVolume;
        private BigDecimal averageDailyVelocity;
        private BigDecimal daysOfStockRemaining; // null or -1 if infinite
        private BigDecimal recommendedRestockQuantity;
        private String urgencyLevel; // CRITICAL_NEGATIVE, LOW_OR_SOON, WATCH, HEALTHY
        private String reason;

        public RestockRecommendationItem(UUID productId, String productName, String baseUnit, BigDecimal currentStock, BigDecimal minStockThreshold, BigDecimal historicalSalesVolume, BigDecimal averageDailyVelocity, BigDecimal daysOfStockRemaining, BigDecimal recommendedRestockQuantity, String urgencyLevel, String reason) {
            this.productId = productId;
            this.productName = productName;
            this.baseUnit = baseUnit;
            this.currentStock = currentStock;
            this.minStockThreshold = minStockThreshold;
            this.historicalSalesVolume = historicalSalesVolume;
            this.averageDailyVelocity = averageDailyVelocity;
            this.daysOfStockRemaining = daysOfStockRemaining;
            this.recommendedRestockQuantity = recommendedRestockQuantity;
            this.urgencyLevel = urgencyLevel;
            this.reason = reason;
        }

        public UUID getProductId() { return productId; }
        public String getProductName() { return productName; }
        public String getBaseUnit() { return baseUnit; }
        public BigDecimal getCurrentStock() { return currentStock; }
        public BigDecimal getMinStockThreshold() { return minStockThreshold; }
        public BigDecimal getHistoricalSalesVolume() { return historicalSalesVolume; }
        public BigDecimal getAverageDailyVelocity() { return averageDailyVelocity; }
        public BigDecimal getDaysOfStockRemaining() { return daysOfStockRemaining; }
        public BigDecimal getRecommendedRestockQuantity() { return recommendedRestockQuantity; }
        public String getUrgencyLevel() { return urgencyLevel; }
        public String getReason() { return reason; }
    }

    public static class InventoryRecommendationsResponse {
        private List<RestockRecommendationItem> recommendations;
        private BigDecimal inventoryValuation; // null for employee

        public InventoryRecommendationsResponse(List<RestockRecommendationItem> recommendations, BigDecimal inventoryValuation) {
            this.recommendations = recommendations;
            this.inventoryValuation = inventoryValuation;
        }

        public List<RestockRecommendationItem> getRecommendations() { return recommendations; }
        public BigDecimal getInventoryValuation() { return inventoryValuation; }
    }
}
