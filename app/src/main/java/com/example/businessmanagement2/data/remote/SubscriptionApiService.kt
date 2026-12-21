package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*
import java.math.BigDecimal

data class RenewSubscriptionRequest(
    val phoneNumber: String
)

data class InvoiceDto(
    val id: String,
    val amount: BigDecimal,
    val currencyCode: String,
    val billingPeriodStart: String,
    val billingPeriodEnd: String,
    val status: String,
    val providerReceiptNumber: String?,
    val paidAt: String?,
    val createdAt: String
)

data class SubscriptionStatusDto(
    val status: String,
    val monthlyAmount: BigDecimal,
    val currencyCode: String,
    val trialEndsAt: String?,
    val currentPeriodEnd: String,
    val daysRemaining: Long,
    val canWrite: Boolean,
    val recentInvoices: List<InvoiceDto>
)

interface SubscriptionApiService {
    @GET("api/v1/businesses/{businessId}/subscription")
    suspend fun getSubscriptionStatus(
        @Path("businessId") businessId: String
    ): Response<ApiResponse<SubscriptionStatusDto>>

    @POST("api/v1/businesses/{businessId}/subscription/renew")
    suspend fun renewSubscription(
        @Path("businessId") businessId: String,
        @Body request: RenewSubscriptionRequest
    ): Response<ApiResponse<Map<String, String>>>
}
