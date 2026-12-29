package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.remote.DashboardApiService
import com.example.businessmanagement2.data.remote.DashboardDto
import com.example.businessmanagement2.data.remote.ProductSummaryDto
import com.example.businessmanagement2.data.remote.TransactionSummaryDto
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepository @Inject constructor(
    private val dashboardApiService: DashboardApiService,
    private val saleDao: SaleDao,
    private val productDao: ProductDao,
    private val syncDao: SyncDao,
    private val syncManager: SyncManager,
    private val tokenStorage: TokenStorage
) {
    suspend fun getDashboard(): Result<DashboardDto> {
        val businessId = tokenStorage.cachedActiveBusinessId ?: tokenStorage.activeBusinessIdFlow.first()
        if (businessId.isNullOrBlank()) {
            return Result.failure(Exception("No active business selected"))
        }

        try {
            val unsynced = syncDao.getUnsyncedOperations(businessId)
            if (unsynced.isNotEmpty()) {
                syncManager.syncNow(businessId)
            }
        } catch (ignored: Exception) {}

        return try {
            val response = dashboardApiService.getDashboard(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                val data = response.body()?.data
                if (data != null) {
                    Result.success(data)
                } else {
                    getFallbackDashboard(businessId, "Sync failed — showing cached data")
                }
            } else {
                getFallbackDashboard(businessId, "Sync failed — showing cached data")
            }
        } catch (e: IOException) {
            getFallbackDashboard(businessId, "Offline mode • showing local cache")
        } catch (e: Exception) {
            getFallbackDashboard(businessId, "Sync failed — showing cached data")
        }
    }

    private suspend fun getFallbackDashboard(businessId: String, alertMsg: String): Result<DashboardDto> {
        return try {
            val sales = saleDao.getSalesForBusiness(businessId)
            val products = productDao.getProductsForBusiness(businessId)

            val weekAgoMillis = System.currentTimeMillis() - (7L * 24L * 3600L * 1000L)
            val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            val weeklySales = sales.filter { s ->
                try {
                    val date = dateFormat.parse(s.soldAt) ?: Date()
                    date.time >= weekAgoMillis
                } catch (ex: Exception) {
                    true
                }
            }

            val totalRev = weeklySales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalAmount) }
            val totalProfit = weeklySales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.grossProfit ?: BigDecimal.ZERO) }
            val valuation = products.fold(BigDecimal.ZERO) { acc, p ->
                acc.add(p.currentStock.max(BigDecimal.ZERO).multiply(p.purchaseCost))
            }
            val lowStock = products.filter { it.currentStock <= it.minStockThreshold }.map { p ->
                ProductSummaryDto(p.id, p.name, p.currentStock, p.baseUnit, p.sellingPrice)
            }

            val recent = weeklySales.take(5).map { s ->
                val tenders = saleDao.getSaleTenders(s.id)
                val codes = tenders.mapNotNull { it.mpesaReceiptCode }.filter { it.isNotBlank() }.distinct()
                TransactionSummaryDto(s.id, s.receiptNumber, s.totalAmount, s.soldAt, codes)
            }

            val fallbackDto = DashboardDto(
                weeklySalesCount = weeklySales.size.toLong(),
                weeklyRevenue = totalRev,
                weeklyGrossProfit = totalProfit,
                inventoryValuation = valuation,
                lowStockProducts = lowStock,
                bestSellingProducts = emptyList(),
                slowMovingProducts = emptyList(),
                recentTransactions = recent,
                alerts = listOf(alertMsg)
            )
            Result.success(fallbackDto)
        } catch (inner: Exception) {
            Result.failure(inner)
        }
    }
}
