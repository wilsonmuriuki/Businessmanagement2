package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.StockMovementDao
import com.example.businessmanagement2.data.local.entity.StockMovementEntity
import com.example.businessmanagement2.data.remote.CreateMovementRequest
import com.example.businessmanagement2.data.remote.CreateStockCountRequest
import com.example.businessmanagement2.data.remote.InventoryApiService
import com.example.businessmanagement2.data.remote.InventorySummaryDto
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InventoryRepository @Inject constructor(
    private val inventoryApiService: InventoryApiService,
    private val stockMovementDao: StockMovementDao,
    private val productDao: ProductDao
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
        reason: String? = null
    ): Result<StockMovementEntity> {
        return try {
            val request = CreateMovementRequest(productId, movementType, quantity, unit, unitPurchaseCost, reason)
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
                Result.failure(Exception(response.body()?.message ?: "Failed to record movement"))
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
