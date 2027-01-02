package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*
import java.math.BigDecimal
import java.util.UUID

data class TenderRequest(
    val tenderType: String = "CASH", // CASH, MPESA_TILL
    val amount: BigDecimal,
    val mpesaReceiptCode: String? = null,
    val senderName: String? = null,
    val mpesaTimestamp: String? = null
)

data class TenderDto(
    val id: String,
    val saleId: String,
    val businessId: String,
    val tenderType: String,
    val amount: BigDecimal,
    val mpesaReceiptCode: String?,
    val senderName: String?,
    val mpesaTimestamp: String?,
    val createdAt: String
)

data class MpesaTransactionDto(
    val id: String,
    val businessId: String?,
    val mpesaReceiptNumber: String,
    val amount: BigDecimal,
    val senderName: String?,
    val msisdnMasked: String?,
    val mpesaTimestamp: String,
    val status: String,
    val tillNumber: String?,
    val createdAt: String
)

data class SaleItemRequest(
    val productId: String,
    val quantity: BigDecimal,
    val unit: String,
    val lineDiscount: BigDecimal = BigDecimal.ZERO
)

data class CompleteSaleRequest(
    val id: String? = null,
    val receiptNumber: String? = null,
    val soldAt: String? = null,
    val items: List<SaleItemRequest>,
    val discountAmount: BigDecimal = BigDecimal.ZERO,
    val paymentMethod: String = "CASH",
    val notes: String? = null,
    val clientOperationId: UUID = UUID.randomUUID(),
    val tenders: List<TenderRequest>? = null,
    val mpesaReceiptCode: String? = null,
    val senderName: String? = null,
    val mpesaTimestamp: String? = null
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
    val paidTotal: BigDecimal? = null,
    val status: String? = "PAID",
    val notes: String?,
    val soldAt: String,
    val items: List<SaleItemDto>,
    val tenders: List<TenderDto>? = null,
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

    @POST("api/v1/businesses/{businessId}/sales/{saleId}/tenders")
    suspend fun addTender(
        @Path("businessId") businessId: String,
        @Path("saleId") saleId: String,
        @Body request: TenderRequest
    ): Response<ApiResponse<SaleDto>>

    @GET("api/v1/businesses/{businessId}/mpesa/transactions/unmatched")
    suspend fun getUnmatchedMpesaTransactions(
        @Path("businessId") businessId: String,
        @Query("amount") amount: BigDecimal? = null,
        @Query("sinceMinutes") sinceMinutes: Int = 60,
        @Query("includeAll") includeAll: Boolean = false
    ): Response<ApiResponse<List<MpesaTransactionDto>>>
}
