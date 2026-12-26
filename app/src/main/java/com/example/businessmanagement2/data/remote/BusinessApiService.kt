package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*

data class CreateBusinessRequest(
    val name: String,
    val businessType: String,
    val location: String,
    val contactPhone: String,
    val currencyCode: String = "KES"
)

data class UpdateBusinessRequest(
    val name: String? = null,
    val businessType: String? = null,
    val location: String? = null,
    val contactPhone: String? = null,
    val currencyCode: String? = null
)

data class MpesaSettingsRequest(
    val mpesaStoreNumber: String,
    val mpesaTillNumber: String
)

data class SubscriptionSummaryDto(
    val id: String,
    val planCode: String,
    val status: String,
    val monthlyAmount: String,
    val currencyCode: String,
    val trialEndsAt: String?,
    val currentPeriodEnd: String
)

data class BusinessDto(
    val id: String,
    val name: String,
    val businessType: String,
    val location: String,
    val contactPhone: String,
    val currencyCode: String,
    val tillNumber: String? = null,
    val mpesaStoreNumber: String? = null,
    val mpesaTillNumber: String? = null,
    val mpesaC2bStatus: String = "NOT_CONFIGURED",
    val role: String,
    val subscription: SubscriptionSummaryDto?
)

interface BusinessApiService {
    @POST("api/v1/businesses")
    suspend fun createBusiness(@Body request: CreateBusinessRequest): Response<ApiResponse<BusinessDto>>

    @GET("api/v1/businesses")
    suspend fun getUserBusinesses(): Response<ApiResponse<List<BusinessDto>>>

    @GET("api/v1/businesses/{businessId}")
    suspend fun getBusinessDetail(@Path("businessId") businessId: String): Response<ApiResponse<BusinessDto>>

    @PATCH("api/v1/businesses/{businessId}")
    suspend fun updateBusiness(@Path("businessId") businessId: String, @Body request: UpdateBusinessRequest): Response<ApiResponse<BusinessDto>>

    @PUT("api/v1/businesses/{businessId}/mpesa-settings")
    suspend fun updateMpesaSettings(@Path("businessId") businessId: String, @Body request: MpesaSettingsRequest): Response<ApiResponse<BusinessDto>>
}
