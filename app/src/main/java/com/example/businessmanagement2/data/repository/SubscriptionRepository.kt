package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.remote.RenewSubscriptionRequest
import com.example.businessmanagement2.data.remote.SubscriptionApiService
import com.example.businessmanagement2.data.remote.SubscriptionStatusDto
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubscriptionRepository @Inject constructor(
    private val subscriptionApiService: SubscriptionApiService,
    private val tokenStorage: TokenStorage
) {
    suspend fun getSubscriptionStatus(targetBusinessId: String? = null): Result<SubscriptionStatusDto> {
        return try {
            val businessId = targetBusinessId
                ?: tokenStorage.cachedActiveBusinessId
                ?: tokenStorage.activeBusinessIdFlow.first()
            if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

            val response = subscriptionApiService.getSubscriptionStatus(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch subscription"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renewSubscription(phoneNumber: String, targetBusinessId: String? = null): Result<String?> {
        return try {
            val businessId = targetBusinessId
                ?: tokenStorage.cachedActiveBusinessId
                ?: tokenStorage.activeBusinessIdFlow.first()
            if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

            val response = subscriptionApiService.renewSubscription(businessId, RenewSubscriptionRequest(phoneNumber))
            if (response.isSuccessful && response.body()?.success == true) {
                val checkoutId = response.body()?.data?.get("checkoutRequestId")
                Result.success(checkoutId)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Renewal failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
