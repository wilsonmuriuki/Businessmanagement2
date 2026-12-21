package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.math.BigDecimal

data class SalesSeriesPointDto(
    val periodLabel: String,
    val periodStart: String,
    val periodEnd: String,
    val salesCount: Long,
    val revenue: BigDecimal,
    val grossProfit: BigDecimal?,
    val grossMarginPercent: BigDecimal?
)

data class SalesAnalyticsDto(
    val points: List<SalesSeriesPointDto>,
    val totalSalesCount: Long,
    val totalRevenue: BigDecimal,
    val totalGrossProfit: BigDecimal?,
    val overallGrossMarginPercent: BigDecimal?
)

data class ProductPerformanceItemDto(
    val productId: String,
    val productName: String,
    val category: String,
    val quantitySold: BigDecimal,
    val revenue: BigDecimal,
    val totalProfit: BigDecimal?,
    val marginPercent: BigDecimal?
)

data class ProductAnalyticsDto(
    val bestSelling: List<ProductPerformanceItemDto>,
    val slowMoving: List<ProductPerformanceItemDto>,
    val topRevenue: List<ProductPerformanceItemDto>,
    val mostProfitable: List<ProductPerformanceItemDto>?
)

data class RestockRecommendationItemDto(
    val productId: String,
    val productName: String,
    val baseUnit: String,
    val currentStock: BigDecimal,
    val minStockThreshold: BigDecimal,
    val historicalSalesVolume: BigDecimal,
    val averageDailyVelocity: BigDecimal,
    val daysOfStockRemaining: BigDecimal?,
    val recommendedRestockQuantity: BigDecimal,
    val urgencyLevel: String,
    val reason: String
)

data class InventoryRecommendationsDto(
    val recommendations: List<RestockRecommendationItemDto>,
    val inventoryValuation: BigDecimal?
)

interface AnalyticsApiService {
    @GET("api/v1/businesses/{businessId}/analytics/sales")
    suspend fun getSalesAnalytics(
        @Path("businessId") businessId: String,
        @Query("granularity") granularity: String = "DAILY",
        @Query("days") days: Int = 30
    ): Response<ApiResponse<SalesAnalyticsDto>>

    @GET("api/v1/businesses/{businessId}/analytics/products")
    suspend fun getProductAnalytics(
        @Path("businessId") businessId: String,
        @Query("days") days: Int = 30,
        @Query("limit") limit: Int = 10
    ): Response<ApiResponse<ProductAnalyticsDto>>

    @GET("api/v1/businesses/{businessId}/analytics/inventory-recommendations")
    suspend fun getInventoryRecommendations(
        @Path("businessId") businessId: String,
        @Query("lookbackDays") lookbackDays: Int = 14,
        @Query("coverDays") coverDays: Int = 7
    ): Response<ApiResponse<InventoryRecommendationsDto>>
}
