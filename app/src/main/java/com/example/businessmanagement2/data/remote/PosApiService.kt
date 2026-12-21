package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*
import java.math.BigDecimal
import java.util.UUID

data class SaleItemRequest(
    val productId: String,
    val quantity: BigDecimal,
    val unit: String,
    val lineDiscount: BigDecimal = BigDecimal.ZERO
)

data class CompleteSaleRequest(
    val items: List<SaleItemRequest>,
    val discountAmount: BigDecimal = BigDecimal.ZERO,
    val paymentMethod: String = "CASH",
    val notes: String? = null,
    val clientOperationId: UUID = UUID.randomUUID()
)

data class SaleItemDto(
    val id: String,
    val productId: String,
    val productNameSnapshot: String,
    val baseUnitSnapshot: String,
    val inputQuantity: BigDecimal,
    val inputUnit: String,
    val baseQuantity: BigDecimal,
    val unitSellingPrice: BigDecimal,
    val unitPurchaseCost: BigDecimal?,
    val lineDiscount: BigDecimal,
    val lineTotal: BigDecimal,
    val lineCost: BigDecimal?,
    val lineProfit: BigDecimal?
)

data class SaleDto(
    val id: String,
    val businessId: String,
    val receiptNumber: String,
    val recordedByUserId: String,
    val subtotalAmount: BigDecimal,
    val discountAmount: BigDecimal,
    val totalAmount: BigDecimal,
    val totalCost: BigDecimal?,
    val grossProfit: BigDecimal?,
    val paymentMethod: String,
    val notes: String?,
    val soldAt: String,
    val items: List<SaleItemDto>,
    val lowOrNegativeStockWarnings: List<String>
)

interface PosApiService {
    @POST("api/v1/businesses/{businessId}/sales")
    suspend fun completeSale(
        @Path("businessId") businessId: String,
        @Body request: CompleteSaleRequest
    ): Response<ApiResponse<SaleDto>>

    @GET("api/v1/businesses/{businessId}/sales")
    suspend fun getSales(
        @Path("businessId") businessId: String
    ): Response<ApiResponse<List<SaleDto>>>

    @GET("api/v1/businesses/{businessId}/sales/{saleId}")
    suspend fun getSaleById(
        @Path("businessId") businessId: String,
        @Path("saleId") saleId: String
    ): Response<ApiResponse<SaleDto>>
}
