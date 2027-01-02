package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.remote.DashboardDto
import com.example.businessmanagement2.data.remote.ProductSummaryDto
import com.example.businessmanagement2.data.remote.TransactionSummaryDto
import com.example.businessmanagement2.util.TimeFormatting
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import java.math.BigDecimal
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepository @Inject constructor(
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

        var syncAlert: String? = null
        try {
            val unsynced = syncDao.getUnsyncedOperations(businessId)
            if (unsynced.isNotEmpty()) {
                val success = syncManager.syncNow(businessId)
                if (!success) {
                    syncAlert = "Offline mode • ${unsynced.size} pending sync items"
                }
            } else {
                syncManager.syncNow(businessId)
            }
        } catch (e: Exception) {
            val unsyncedCount = try { syncDao.getUnsyncedOperations(businessId).size } catch (_: Exception) { 0 }
            syncAlert = if (unsyncedCount > 0) "Offline mode • $unsyncedCount pending sync items" else "Offline mode • showing local cache"
        }

        return getRoomSourceOfTruthDashboard(businessId, syncAlert)
    }

    suspend fun syncNow(businessId: String) {
        syncManager.syncNow(businessId)
    }

    private suspend fun getRoomSourceOfTruthDashboard(businessId: String, syncAlert: String?): Result<DashboardDto> {
        return try {
            val sales = saleDao.getSalesForBusiness(businessId)
            val unsyncedOps = syncDao.getUnsyncedOperations(businessId)
            val pendingSyncCount = unsyncedOps.size

            val nairobiTz = TimeZone.getTimeZone("Africa/Nairobi")
            val cal = Calendar.getInstance(nairobiTz)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.DAY_OF_YEAR, -6)
            val weekStartMillis = cal.timeInMillis

            val weeklySales = sales.filter { s ->
                try {
                    val parsed = TimeFormatting.parseIsoTimestamp(s.soldAt)
                    if (parsed != null) {
                        parsed.time >= weekStartMillis
                    } else {
                        false
                    }
                } catch (ex: Exception) {
                    false
                }
            }

            val totalRev = weeklySales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.totalAmount) }
            val totalProfit = weeklySales.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.grossProfit ?: BigDecimal.ZERO) }
            val products = productDao.getProductsForBusiness(businessId)
            val valuation = products.fold(BigDecimal.ZERO) { acc, p ->
                acc.add(p.currentStock.max(BigDecimal.ZERO).multiply(p.purchaseCost))
            }
            val lowStock = products.filter { p -> p.currentStock <= p.minStockThreshold }.map { p ->
                ProductSummaryDto(p.id, p.name, p.currentStock, p.baseUnit, p.sellingPrice)
            }

            val recent = weeklySales.take(5).map { s ->
                val tenders = saleDao.getSaleTenders(s.id)
                val codes = tenders.mapNotNull { it.mpesaReceiptCode }.filter { it.isNotBlank() }.distinct()
                TransactionSummaryDto(s.id, s.receiptNumber, s.totalAmount, s.soldAt, codes)
            }

            val alertsList = mutableListOf<String>()
            if (syncAlert != null) {
                alertsList.add(syncAlert)
            }
            if (pendingSyncCount > 0) {
                alertsList.add("Pending sync items: $pendingSyncCount • Tap to Sync Now")
            }

            val conflictOps = unsyncedOps.filter { it.status == "CONFLICT" || it.status == "REJECTED" || !it.lastError.isNullOrBlank() }
            if (conflictOps.isNotEmpty()) {
                val errDetails = conflictOps.first().lastError ?: "Operation rejected or conflicted"
                alertsList.add("Sync Error: ${conflictOps.size} item(s) failed ($errDetails) • Tap to Resolve")
            }

            val stateEntity = syncDao.getSyncStateFlow(businessId).firstOrNull()
            if (stateEntity?.lastSyncedAt != null) {
                val formattedSyncedAt = TimeFormatting.formatLocalTransactionTime(stateEntity.lastSyncedAt)
                alertsList.add("Synced at: $formattedSyncedAt (EAT)")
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
                alerts = alertsList
            )
            Result.success(fallbackDto)
        } catch (inner: Exception) {
            Result.failure(inner)
        }
    }
}
