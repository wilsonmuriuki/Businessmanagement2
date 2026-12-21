package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.remote.DashboardApiService
import com.example.businessmanagement2.data.remote.DashboardDto
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepository @Inject constructor(
    private val dashboardApiService: DashboardApiService,
    private val tokenStorage: TokenStorage
) {
    suspend fun getDashboard(): Result<DashboardDto> {
        return try {
            val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
            if (businessId.isNullOrBlank()) {
                return Result.failure(Exception("No active business selected"))
            }

            val response = dashboardApiService.getDashboard(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                val data = response.body()?.data ?: throw Exception("Invalid response data")
                Result.success(data)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch dashboard"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
