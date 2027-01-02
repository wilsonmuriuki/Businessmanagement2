package com.example.businessmanagement2.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.StockMovementDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.local.entity.StockMovementEntity
import com.example.businessmanagement2.data.local.entity.SyncQueueEntity
import com.example.businessmanagement2.data.remote.CreateMovementRequest
import com.example.businessmanagement2.data.remote.CreateStockCountRequest
import com.example.businessmanagement2.data.remote.InventoryApiService
import com.example.businessmanagement2.data.remote.InventorySummaryDto
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InventoryRepository @Inject constructor(
    private val inventoryApiService: InventoryApiService,
    private val stockMovementDao: StockMovementDao,
    private val productDao: ProductDao,
    private val syncDao: SyncDao,
    @param:ApplicationContext private val context: Context
) {
    fun getMovementsFlow(businessId: String): Flow<List<StockMovementEntity>> =
        stockMovementDao.getMovementsFlow(businessId)

    suspend fun fetchAndSyncMovements(businessId: String): Result<List<StockMovementEntity>> {
        return try {
            val response = inventoryApiService.getMovements(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                val dtos = response.body()?.data ?: emptyList()
                val entities = dtos.map { dto ->
                    StockMovementEntity(
                        id = dto.id,
                        businessId = dto.businessId,
                        productId = dto.productId,
                        productName = dto.productName,
                        movementType = dto.movementType,
                        inputQuantity = dto.inputQuantity,
                        inputUnit = dto.inputUnit,
                        baseQuantityDelta = dto.baseQuantityDelta,
                        previousStock = dto.previousStock,
                        resultingStock = dto.resultingStock,
                        unitCost = dto.unitCost,
                        reason = dto.reason,
                        actorName = dto.actorName,
                        occurredAt = dto.occurredAt
                    )
                }
                stockMovementDao.insertMovements(entities)
                Result.success(entities)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch movements"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchSummary(businessId: String): Result<InventorySummaryDto> {
        return try {
            val response = inventoryApiService.getInventorySummary(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: throw Exception("Invalid response"))
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch summary"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordMovement(
        businessId: String,
        productId: String,
        movementType: String,
        quantity: BigDecimal,
        unit: String,
        unitPurchaseCost: BigDecimal? = null,
        reason: String? = null,
        clientOperationId: String = UUID.randomUUID().toString()
    ): Result<StockMovementEntity> {
        return try {
            val clientOpUuid = UUID.fromString(clientOperationId)
            val request = CreateMovementRequest(productId, movementType, quantity, unit, unitPurchaseCost, reason, clientOperationId = clientOpUuid)
            val response = inventoryApiService.recordMovement(businessId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                val entity = StockMovementEntity(
                    id = dto.id,
                    businessId = dto.businessId,
                    productId = dto.productId,
                    productName = dto.productName,
                    movementType = dto.movementType,
                    inputQuantity = dto.inputQuantity,
                    inputUnit = dto.inputUnit,
                    baseQuantityDelta = dto.baseQuantityDelta,
                    previousStock = dto.previousStock,
                    resultingStock = dto.resultingStock,
                    unitCost = dto.unitCost,
                    reason = dto.reason,
                    actorName = dto.actorName,
                    occurredAt = dto.occurredAt
                )
                stockMovementDao.insertMovement(entity)

                val product = productDao.getProductById(productId)
                if (product != null) {
                    productDao.insertProduct(product.copy(currentStock = entity.resultingStock))
                }

                Result.success(entity)
            } else {
                val errorMsg = response.body()?.message ?: response.errorBody()?.string() ?: "Failed to record movement"
                Result.failure(Exception(errorMsg))
            }
        } catch (ioEx: IOException) {
            try {
                val product = productDao.getProductById(productId) ?: throw Exception("Product not found locally")
                val signedDelta = when (movementType.uppercase()) {
                    "STOCK_IN", "ADJUSTMENT_UP" -> quantity
                    else -> quantity.negate()
                }
                val prevStock = product.currentStock
                val resultingStock = prevStock.add(signedDelta)
                val nowStr = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())

                val entity = StockMovementEntity(
                    id = clientOperationId,
                    businessId = businessId,
                    productId = productId,
                    productName = product.name,
                    movementType = movementType.uppercase(),
                    inputQuantity = quantity,
                    inputUnit = unit,
                    baseQuantityDelta = signedDelta,
                    previousStock = prevStock,
                    resultingStock = resultingStock,
                    unitCost = unitPurchaseCost ?: product.purchaseCost,
                    reason = reason ?: "Offline stock movement",
                    actorName = "Local User",
                    occurredAt = nowStr
                )
                stockMovementDao.insertMovement(entity)
                productDao.insertProduct(product.copy(currentStock = resultingStock))

                val payloadMap = mapOf(
                    "productId" to productId,
                    "movementType" to movementType.uppercase(),
                    "quantity" to quantity.toPlainString(),
                    "unit" to unit,
                    "unitPurchaseCost" to unitPurchaseCost?.toPlainString(),
                    "reason" to reason,
                    "clientOperationId" to clientOperationId
                )
                val payloadJson = Gson().toJson(payloadMap)

                syncDao.insertQueueItem(
                    SyncQueueEntity(
                        operationId = clientOperationId,
                        businessId = businessId,
                        operationType = "RECORD_STOCK_MOVEMENT",
                        payloadJson = payloadJson,
                        occurredAt = nowStr,
                        status = "PENDING",
                        retryCount = 0,
                        lastError = null,
                        createdAt = nowStr
                    )
                )

                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val oneTimeRequest = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(constraints)
                    .build()
                WorkManager.getInstance(context).enqueue(oneTimeRequest)

                Result.success(entity)
            } catch (inner: Exception) {
                Result.failure(inner)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordStockCount(
        businessId: String,
        productId: String,
        countedQuantity: BigDecimal,
        unit: String,
        reason: String? = null
    ): Result<StockMovementEntity> {
        return try {
            val request = CreateStockCountRequest(productId, countedQuantity, unit, reason)
            val response = inventoryApiService.recordStockCount(businessId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                val entity = StockMovementEntity(
                    id = dto.id,
                    businessId = dto.businessId,
                    productId = dto.productId,
                    productName = dto.productName,
                    movementType = dto.movementType,
                    inputQuantity = dto.inputQuantity,
                    inputUnit = dto.inputUnit,
                    baseQuantityDelta = dto.baseQuantityDelta,
                    previousStock = dto.previousStock,
                    resultingStock = dto.resultingStock,
                    unitCost = dto.unitCost,
                    reason = dto.reason,
                    actorName = dto.actorName,
                    occurredAt = dto.occurredAt
                )
                stockMovementDao.insertMovement(entity)

                val product = productDao.getProductById(productId)
                if (product != null) {
                    productDao.insertProduct(product.copy(currentStock = entity.resultingStock))
                }

                Result.success(entity)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to record stock count"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
