package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.BusinessDao
import com.example.businessmanagement2.data.remote.RenewSubscriptionRequest
import com.example.businessmanagement2.data.remote.SubscriptionApiService
import com.example.businessmanagement2.data.remote.SubscriptionStatusDto
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubscriptionRepository @Inject constructor(
    private val subscriptionApiService: SubscriptionApiService,
    private val businessDao: BusinessDao,
    private val tokenStorage: TokenStorage
) {
    suspend fun getSubscriptionStatus(targetBusinessId: String? = null): Result<SubscriptionStatusDto> {
        val businessId = targetBusinessId
            ?: tokenStorage.cachedActiveBusinessId
            ?: tokenStorage.activeBusinessIdFlow.first()
        if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

        return try {
            val response = subscriptionApiService.getSubscriptionStatus(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                val data = response.body()?.data ?: throw Exception("Invalid response")
                val biz = businessDao.getBusinessById(businessId)
                if (biz != null) {
                    businessDao.insertBusiness(biz.copy(subscriptionStatus = data.status))
                }
                Result.success(data)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch subscription"))
            }
        } catch (e: Exception) {
            val biz = businessDao.getBusinessById(businessId)
            if (biz != null) {
                val cachedDto = SubscriptionStatusDto(
                    status = biz.subscriptionStatus.ifBlank { "ACTIVE" },
                    monthlyAmount = BigDecimal("300.00"),
                    currencyCode = "KES",
                    trialEndsAt = biz.trialEndsAt,
                    currentPeriodEnd = "2026-12-31T23:59:59Z",
                    daysRemaining = 30L,
                    canWrite = true,
                    recentInvoices = emptyList()
                )
                return Result.success(cachedDto)
            }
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
