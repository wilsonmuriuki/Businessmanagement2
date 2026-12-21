package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.remote.*
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalyticsRepository @Inject constructor(
    private val analyticsApiService: AnalyticsApiService,
    private val tokenStorage: TokenStorage
) {
    suspend fun getSalesAnalytics(granularity: String, days: Int): Result<SalesAnalyticsDto> {
        return try {
            val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
            if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

            val response = analyticsApiService.getSalesAnalytics(businessId, granularity, days)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch sales analytics"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProductAnalytics(days: Int, limit: Int = 10): Result<ProductAnalyticsDto> {
        return try {
            val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
            if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

            val response = analyticsApiService.getProductAnalytics(businessId, days, limit)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch product analytics"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getInventoryRecommendations(lookbackDays: Int = 14, coverDays: Int = 7): Result<InventoryRecommendationsDto> {
        return try {
            val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
            if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

            val response = analyticsApiService.getInventoryRecommendations(businessId, lookbackDays, coverDays)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch recommendations"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
