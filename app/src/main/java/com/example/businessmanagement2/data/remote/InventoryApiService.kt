package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*
import java.math.BigDecimal
import java.util.UUID

data class CreateMovementRequest(
    val productId: String,
    val movementType: String,
    val quantity: BigDecimal,
    val unit: String,
    val unitPurchaseCost: BigDecimal? = null,
    val reason: String? = null,
    val clientOperationId: UUID = UUID.randomUUID()
)

data class CreateStockCountRequest(
    val productId: String,
    val countedQuantity: BigDecimal,
    val unit: String,
    val reason: String? = null,
    val clientOperationId: UUID = UUID.randomUUID()
)

data class StockMovementDto(
    val id: String,
    val businessId: String,
    val productId: String,
    val productName: String,
    val movementType: String,
    val inputQuantity: BigDecimal,
    val inputUnit: String,
    val baseQuantityDelta: BigDecimal,
    val previousStock: BigDecimal,
    val resultingStock: BigDecimal,
    val unitCost: BigDecimal?,
    val reason: String?,
    val actorName: String,
    val occurredAt: String
)

data class InventorySummaryDto(
    val totalSkuCount: Long,
    val lowStockCount: Long,
    val negativeStockCount: Long,
    val totalValuation: BigDecimal?
)

interface InventoryApiService {
    @POST("api/v1/businesses/{businessId}/inventory/movements")
    suspend fun recordMovement(
        @Path("businessId") businessId: String,
        @Body request: CreateMovementRequest
    ): Response<ApiResponse<StockMovementDto>>

    @POST("api/v1/businesses/{businessId}/inventory/stock-counts")
    suspend fun recordStockCount(
        @Path("businessId") businessId: String,
        @Body request: CreateStockCountRequest
    ): Response<ApiResponse<StockMovementDto>>

    @GET("api/v1/businesses/{businessId}/inventory/movements")
    suspend fun getMovements(
        @Path("businessId") businessId: String,
        @Query("productId") productId: String? = null,
        @Query("movementType") movementType: String? = null
    ): Response<ApiResponse<List<StockMovementDto>>>

    @GET("api/v1/businesses/{businessId}/inventory/summary")
    suspend fun getInventorySummary(
        @Path("businessId") businessId: String
    ): Response<ApiResponse<InventorySummaryDto>>
}
