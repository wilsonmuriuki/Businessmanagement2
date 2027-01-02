package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.remote.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalyticsRepository @Inject constructor(
    private val analyticsApiService: AnalyticsApiService,
    private val saleDao: SaleDao,
    private val productDao: ProductDao,
    private val tokenStorage: TokenStorage
) {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    fun getTendersFlow(businessId: String): Flow<List<ReceiptTenderEntity>> = saleDao.getTendersFlow(businessId)

    suspend fun getSalesAnalytics(granularity: String, days: Int): Result<SalesAnalyticsDto> {
        val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
        if (businessId.isNullOrBlank()) return Result.failure(Exception("No active business"))

        return try {
            val response = analyticsApiService.getSalesAnalytics(businessId, granularity, days)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                getLocalSalesAnalytics(businessId, days)
            }
        } catch (e: Exception) {
            getLocalSalesAnalytics(businessId, days)
        }
    }

    private suspend fun getLocalSalesAnalytics(businessId: String, days: Int): Result<SalesAnalyticsDto> {
        return try {
            val sales = saleDao.getSalesForBusiness(businessId)
            val cutoffMillis = System.currentTimeMillis() - (days.toLong() * 24L * 3600L * 1000L)

            val filteredSales = sales.filter { s ->
                try {
                    val date = dateFormat.parse(s.soldAt) ?: Date()
                    date.time >= cutoffMillis
                } catch (ex: Exception) {
                    true
                }
            }

            val totalRev = filteredSales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalAmount) }
            val totalProfit = filteredSales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.grossProfit ?: BigDecimal.ZERO) }
            val margin = if (totalRev > BigDecimal.ZERO) {
                totalProfit.divide(totalRev, 4, RoundingMode.HALF_UP).multiply(BigDecimal(100)).setScale(1, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP)
            }

            val fallback = SalesAnalyticsDto(
                points = emptyList(),
                totalSalesCount = filteredSales.size.toLong(),
                totalRevenue = totalRev,
                totalGrossProfit = totalProfit,
                overallGrossMarginPercent = margin
            )
            Result.success(fallback)
        } catch (inner: Exception) {
            Result.failure(inner)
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
                getLocalProductAnalytics(businessId, days, limit)
            }
        } catch (e: Exception) {
            getLocalProductAnalytics(businessId, days, limit)
        }
    }

    private suspend fun getLocalProductAnalytics(businessId: String, days: Int, limit: Int): Result<ProductAnalyticsDto> {
        return try {
            val sales = saleDao.getSalesForBusiness(businessId)
            val cutoffMillis = System.currentTimeMillis() - (days.toLong() * 24L * 3600L * 1000L)
            val filteredSales = sales.filter { s ->
                try {
                    val date = dateFormat.parse(s.soldAt) ?: Date()
                    date.time >= cutoffMillis
                } catch (ex: Exception) {
                    true
                }
            }

            val productMap = mutableMapOf<String, ProductPerformanceItemDto>()
            for (s in filteredSales) {
                val items = saleDao.getSaleItems(s.id)
                for (item in items) {
                    val existing = productMap.getOrPut(item.productId) {
                        ProductPerformanceItemDto(
                            productId = item.productId,
                            productName = item.productNameSnapshot,
                            category = "General",
                            quantitySold = BigDecimal.ZERO,
                            revenue = BigDecimal.ZERO,
                            totalProfit = BigDecimal.ZERO,
                            marginPercent = BigDecimal.ZERO
                        )
                    }
                    val newQty = existing.quantitySold.add(item.baseQuantity)
                    val newRev = existing.revenue.add(item.lineTotal)
                    val lineProf = item.lineProfit ?: BigDecimal.ZERO
                    val newProfit = (existing.totalProfit ?: BigDecimal.ZERO).add(lineProf)
                    val margin = if (newRev > BigDecimal.ZERO) newProfit.divide(newRev, 4, RoundingMode.HALF_UP).multiply(BigDecimal(100)).setScale(1, RoundingMode.HALF_UP) else BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP)

                    productMap[item.productId] = ProductPerformanceItemDto(
                        productId = item.productId,
                        productName = item.productNameSnapshot,
                        category = "General",
                        quantitySold = newQty,
                        revenue = newRev,
                        totalProfit = newProfit,
                        marginPercent = margin
                    )
                }
            }

            val list = productMap.values.toList()
            val bestSelling = list.sortedByDescending { it.quantitySold }.take(limit)
            val topRevenue = list.sortedByDescending { it.revenue }.take(limit)
            val mostProfitable = list.sortedByDescending { it.totalProfit ?: BigDecimal.ZERO }.take(limit)
            val slowMoving = list.sortedBy { it.quantitySold }.take(limit)

            val fallback = ProductAnalyticsDto(
                bestSelling = bestSelling,
                slowMoving = slowMoving,
                topRevenue = topRevenue,
                mostProfitable = mostProfitable
            )
            Result.success(fallback)
        } catch (inner: Exception) {
            Result.failure(inner)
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
                getLocalInventoryRecommendations(businessId)
            }
        } catch (e: Exception) {
            getLocalInventoryRecommendations(businessId)
        }
    }

    private suspend fun getLocalInventoryRecommendations(businessId: String): Result<InventoryRecommendationsDto> {
        return try {
            val products = productDao.getProductsForBusiness(businessId)
            val recs = products.map { p ->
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
                    urgencyLevel = if (p.currentStock <= p.minStockThreshold) (if (p.currentStock < BigDecimal.ZERO) "CRITICAL_NEGATIVE" else "LOW_OR_SOON") else "HEALTHY",
                    reason = if (p.currentStock <= p.minStockThreshold) "Stock at or below minimum threshold" else "Stock level is sufficient"
                )
            }
            val valuation = products.fold(BigDecimal.ZERO) { acc, p ->
                acc.add(p.currentStock.max(BigDecimal.ZERO).multiply(p.purchaseCost))
            }
            val fallback = InventoryRecommendationsDto(
                recommendations = recs,
                inventoryValuation = valuation
            )
            Result.success(fallback)
        } catch (inner: Exception) {
            Result.failure(inner)
        }
    }
}
