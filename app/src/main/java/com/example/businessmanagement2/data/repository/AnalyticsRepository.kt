package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.remote.*
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalyticsRepository @Inject constructor(
    private val analyticsApiService: AnalyticsApiService,
    private val saleDao: SaleDao,
    private val productDao: ProductDao,
    private val tokenStorage: TokenStorage
) {
    suspend fun getSalesAnalytics(granularity: String, days: Int): Result<SalesAnalyticsDto> {
        val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
        if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

        return try {
            val response = analyticsApiService.getSalesAnalytics(businessId, granularity, days)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch sales analytics"))
            }
        } catch (e: IOException) {
            val sales = saleDao.getSalesForBusiness(businessId)
            val totalRev = sales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalAmount) }
            val totalProfit = sales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.grossProfit) }
            val margin = if (totalRev > BigDecimal.ZERO) {
                totalProfit.divide(totalRev, 4, RoundingMode.HALF_UP).multiply(BigDecimal(100))
            } else {
                BigDecimal.ZERO
            }

            val fallback = SalesAnalyticsDto(
                points = emptyList(),
                totalSalesCount = sales.size.toLong(),
                totalRevenue = totalRev,
                totalGrossProfit = totalProfit,
                overallGrossMarginPercent = margin
            )
            Result.success(fallback)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProductAnalytics(days: Int, limit: Int = 10): Result<ProductAnalyticsDto> {
        val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
        if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

        return try {
            val response = analyticsApiService.getProductAnalytics(businessId, days, limit)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch product analytics"))
            }
        } catch (e: IOException) {
            val fallback = ProductAnalyticsDto(
                bestSelling = emptyList(),
                slowMoving = emptyList(),
                topRevenue = emptyList(),
                mostProfitable = emptyList()
            )
            Result.success(fallback)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getInventoryRecommendations(lookbackDays: Int = 14, coverDays: Int = 7): Result<InventoryRecommendationsDto> {
        val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
        if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

        return try {
            val response = analyticsApiService.getInventoryRecommendations(businessId, lookbackDays, coverDays)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch recommendations"))
            }
        } catch (e: IOException) {
            val products = productDao.getProductsForBusiness(businessId)
            val recs = products.filter { it.currentStock <= it.minStockThreshold }.map { p ->
                RestockRecommendationItemDto(
                    productId = p.id,
                    productName = p.name,
                    baseUnit = p.baseUnit,
                    currentStock = p.currentStock,
                    minStockThreshold = p.minStockThreshold,
                    historicalSalesVolume = BigDecimal.ZERO,
                    averageDailyVelocity = BigDecimal.ZERO,
                    daysOfStockRemaining = BigDecimal.ZERO,
                    recommendedRestockQuantity = p.minStockThreshold.subtract(p.currentStock).max(BigDecimal.ONE),
                    urgencyLevel = if (p.currentStock < BigDecimal.ZERO) "CRITICAL_NEGATIVE" else "LOW_OR_SOON",
                    reason = "Low stock (offline cache)"
                )
            }
            val fallback = InventoryRecommendationsDto(
                recommendations = recs,
                inventoryValuation = BigDecimal.ZERO
            )
            Result.success(fallback)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
