package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import java.math.BigDecimal

data class ProductSummaryDto(
    val id: String,
    val name: String,
    val quantity: BigDecimal,
    val unit: String,
    val price: BigDecimal
)

data class TransactionSummaryDto(
    val id: String,
    val receiptNumber: String,
    val totalAmount: BigDecimal,
    val createdAt: String,
    val mpesaCodes: List<String>? = null
)

data class DashboardDto(
    val weeklySalesCount: Long,
    val weeklyRevenue: BigDecimal,
    val weeklyGrossProfit: BigDecimal?,
    val inventoryValuation: BigDecimal?,
    val lowStockProducts: List<ProductSummaryDto>,
    val bestSellingProducts: List<ProductSummaryDto>,
    val slowMovingProducts: List<ProductSummaryDto>,
    val recentTransactions: List<TransactionSummaryDto>,
    val alerts: List<String>
)

interface DashboardApiService {
    @GET("api/v1/businesses/{businessId}/dashboard")
    suspend fun getDashboard(@Path("businessId") businessId: String): Response<ApiResponse<DashboardDto>>
}
