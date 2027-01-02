package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.dao.StockMovementDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.local.entity.SaleItemEntity
import com.example.businessmanagement2.data.local.entity.SyncQueueEntity
import com.example.businessmanagement2.data.local.entity.SyncStateEntity
import com.example.businessmanagement2.data.remote.SyncApiService
import com.example.businessmanagement2.data.remote.SyncOperationItem
import com.example.businessmanagement2.data.remote.SyncPushRequest
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncManager @Inject constructor(
    private val syncApiService: SyncApiService,
    private val syncDao: SyncDao,
    private val productDao: ProductDao,
    private val saleDao: SaleDao,
    private val stockMovementDao: StockMovementDao,
    private val tokenStorage: TokenStorage
) {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    private val syncMutex = Mutex()

    fun getQueueFlow(businessId: String): Flow<List<SyncQueueEntity>> = syncDao.getQueueFlow(businessId)
    fun getSyncStateFlow(businessId: String): Flow<SyncStateEntity?> = syncDao.getSyncStateFlow(businessId)

    suspend fun enqueueOperation(businessId: String, operationType: String, payload: Map<String, Any?>): String {
        val operationId = payload["clientOperationId"] as? String ?: UUID.randomUUID().toString()
        val payloadJson = Gson().toJson(payload)
        val nowStr = dateFormat.format(Date())
        val entity = SyncQueueEntity(
            operationId = operationId,
            businessId = businessId,
            operationType = operationType,
            payloadJson = payloadJson,
            occurredAt = nowStr,
            status = "PENDING",
            retryCount = 0,
            lastError = null,
            createdAt = nowStr
        )
        syncDao.insertQueueItem(entity)
        return operationId
    }

    suspend fun syncNow(businessId: String): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            try {
                val unsynced = syncDao.getUnsyncedOperations(businessId)
                val nowStr = dateFormat.format(Date())
                if (unsynced.isEmpty()) {
                    val pulled = performPull(businessId)
                    if (pulled) {
                        syncDao.insertSyncState(
                            SyncStateEntity(
                                businessId = businessId,
                                lastSyncedAt = nowStr,
                                lastSyncAttemptAt = nowStr,
                                lastSyncError = null
                            )
                        )
                    }
                    return@withLock true
                }

                val items = unsynced.map { q ->
                    val typeToken = object : TypeToken<Map<String, Any?>?>() {}.type
                    val payloadMap: Map<String, Any?>? = Gson().fromJson(q.payloadJson, typeToken)
                    SyncOperationItem(
                        operationId = q.operationId,
                        operationType = q.operationType,
                        occurredAt = q.occurredAt,
                        payload = payloadMap
                    )
                }

                val response = syncApiService.pushSync(businessId, SyncPushRequest(items))
                if (response.isSuccessful && response.body()?.success == true) {
                    val results = response.body()?.data ?: emptyList()
                    for (res in results) {
                        if (res.status == "APPLIED" || res.status == "DUPLICATE_REPLAY") {
                            syncDao.deleteQueueItem(res.operationId)
                        } else if (res.status == "CONFLICT" || res.status == "REJECTED") {
                            val existing = unsynced.find { it.operationId == res.operationId }
                            if (existing != null) {
                                syncDao.insertQueueItem(
                                    existing.copy(
                                        status = "CONFLICT",
                                        retryCount = existing.retryCount + 1,
                                        lastError = res.message
                                    )
                                )
                            }
                        }
                    }
                    performPull(businessId)
                    syncDao.insertSyncState(
                        SyncStateEntity(
                            businessId = businessId,
                            lastSyncedAt = nowStr,
                            lastSyncAttemptAt = nowStr,
                            lastSyncError = null
                        )
                    )
                    true
                } else {
                    // Do not advance or clear lastSyncedAt on failure
                    syncDao.insertSyncState(
                        SyncStateEntity(
                            businessId = businessId,
                            lastSyncedAt = syncDao.getSyncStateFlow(businessId).firstOrNull()?.lastSyncedAt,
                            lastSyncAttemptAt = nowStr,
                            lastSyncError = "Push sync failed with code ${response.code()}"
                        )
                    )
                    false
                }
            } catch (e: Exception) {
                val nowStr = dateFormat.format(Date())
                val existingState = syncDao.getSyncStateFlow(businessId).firstOrNull()
                syncDao.insertSyncState(
                    SyncStateEntity(
                        businessId = businessId,
                        lastSyncedAt = existingState?.lastSyncedAt,
                        lastSyncAttemptAt = nowStr,
                        lastSyncError = e.message
                    )
                )
                false
            }
        }
    }

    private suspend fun performPull(businessId: String): Boolean {
        return try {
            val state = syncDao.getSyncStateFlow(businessId).firstOrNull()
            val since = state?.lastSyncedAt
            val response = syncApiService.pullSync(businessId, since, 100)
            if (response.isSuccessful && response.body()?.success == true) {
                val data = response.body()?.data ?: return false
                val unsyncedOps = syncDao.getUnsyncedOperations(businessId)
                val pendingProductIds = mutableSetOf<String>()
                for (op in unsyncedOps) {
                    if ("CREATE_SALE" == op.operationType) {
                        try {
                            val mapType = object : TypeToken<Map<String, Any?>?>() {}.type
                            val payload: Map<String, Any?>? = Gson().fromJson(op.payloadJson, mapType)
                            val itemsList = payload?.get("items") as? List<*>
                            itemsList?.forEach { item ->
                                if (item is Map<*, *>) {
                                    val pId = item["productId"] as? String
                                    if (pId != null) pendingProductIds.add(pId)
                                }
                            }
                        } catch (_: Exception) {}
                    } else if ("RECORD_STOCK_MOVEMENT" == op.operationType || "CREATE_PRODUCT" == op.operationType) {
                        try {
                            val mapType = object : TypeToken<Map<String, Any?>?>() {}.type
                            val payload: Map<String, Any?>? = Gson().fromJson(op.payloadJson, mapType)
                            val pId = payload?.get("productId") as? String ?: payload?.get("id") as? String
                            if (pId != null) pendingProductIds.add(pId)
                        } catch (_: Exception) {}
                    }
                }

                val productEntities = data.products.map { dto ->
                    val local = productDao.getProductById(dto.id)
                    val stockToUse = if (pendingProductIds.contains(dto.id) && local != null) {
                        local.currentStock
                    } else {
                        dto.currentStock
                    }

                    ProductEntity(
                        id = dto.id,
                        businessId = dto.businessId,
                        name = dto.name,
                        category = dto.category,
                        barcode = dto.barcode,
                        baseUnit = dto.baseUnit,
                        sellingPrice = dto.sellingPrice,
                        purchaseCost = dto.purchaseCost,
                        currentStock = stockToUse,
                        minStockThreshold = dto.minStockThreshold,
                        isArchived = dto.isArchived,
                        updatedAt = dto.updatedAt
                    )
                }
                productDao.insertProducts(productEntities)

                for (saleDto in data.sales) {
                    val saleEntity = SaleEntity(
                        id = saleDto.id,
                        businessId = saleDto.businessId,
                        receiptNumber = saleDto.receiptNumber,
                        recordedByUserId = saleDto.recordedByUserId,
                        subtotalAmount = saleDto.subtotalAmount,
                        discountAmount = saleDto.discountAmount,
                        totalAmount = saleDto.totalAmount,
                        totalCost = saleDto.totalCost,
                        grossProfit = saleDto.grossProfit,
                        paymentMethod = saleDto.paymentMethod,
                        notes = saleDto.notes,
                        soldAt = saleDto.soldAt,
                        paidTotal = saleDto.paidTotal,
                        status = saleDto.status ?: "PAID"
                    )
                    saleDao.insertSale(saleEntity)

                    val itemEntities = saleDto.items.map { itemDto ->
                        SaleItemEntity(
                            id = itemDto.id,
                            saleId = saleDto.id,
                            businessId = saleDto.businessId,
                            productId = itemDto.productId,
                            productNameSnapshot = itemDto.productNameSnapshot,
                            baseUnitSnapshot = itemDto.baseUnitSnapshot,
                            inputQuantity = itemDto.inputQuantity,
                            inputUnit = itemDto.inputUnit,
                            baseQuantity = itemDto.baseQuantity,
                            unitSellingPrice = itemDto.unitSellingPrice,
                            unitPurchaseCost = itemDto.unitPurchaseCost,
                            lineDiscount = itemDto.lineDiscount,
                            lineTotal = itemDto.lineTotal,
                            lineCost = itemDto.lineCost,
                            lineProfit = itemDto.lineProfit
                        )
                    }
                    saleDao.insertSaleItems(itemEntities)

                    if (!saleDto.tenders.isNullOrEmpty()) {
                        val tenderEntities = saleDto.tenders.map { tenderDto ->
                            ReceiptTenderEntity(
                                id = tenderDto.id,
                                saleId = saleDto.id,
                                businessId = tenderDto.businessId,
                                tenderType = tenderDto.tenderType,
                                amount = tenderDto.amount,
                                mpesaReceiptCode = tenderDto.mpesaReceiptCode,
                                senderName = tenderDto.senderName,
                                mpesaTimestamp = tenderDto.mpesaTimestamp,
                                createdAt = tenderDto.createdAt
                            )
                        }
                        saleDao.insertReceiptTenders(tenderEntities)
                    }
                }
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }
}
