package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.example.businessmanagement2.data.remote.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProductRepository @Inject constructor(
    private val productApiService: ProductApiService,
    private val productDao: ProductDao,
    private val syncDao: SyncDao,
    private val tokenStorage: TokenStorage
) {
    fun getActiveProductsFlow(businessId: String): Flow<List<ProductEntity>> =
        productDao.getActiveProductsFlow(businessId)

    fun searchProductsFlow(businessId: String, search: String): Flow<List<ProductEntity>> =
        productDao.searchProductsFlow(businessId, search)

    fun getLowStockProductsFlow(businessId: String): Flow<List<ProductEntity>> =
        productDao.getLowStockProductsFlow(businessId)

    suspend fun fetchAndSyncProducts(businessId: String, search: String? = null, category: String? = null, lowStockOnly: Boolean? = null): Result<List<ProductEntity>> {
        return try {
            val response = productApiService.getProducts(businessId, search, category, lowStockOnly, false)
            if (response.isSuccessful && response.body()?.success == true) {
                val dtos = response.body()?.data ?: emptyList()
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
                        } catch (ignored: Exception) {}
                    } else if ("RECORD_STOCK_MOVEMENT" == op.operationType) {
                        try {
                            val mapType = object : TypeToken<Map<String, Any?>?>() {}.type
                            val payload: Map<String, Any?>? = Gson().fromJson(op.payloadJson, mapType)
                            val pId = payload?.get("productId") as? String
                            if (pId != null) pendingProductIds.add(pId)
                        } catch (ignored: Exception) {}
                    }
                }

                val entities = dtos.map { dto ->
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
                productDao.insertProducts(entities)
                Result.success(entities)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch products"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createProduct(
        businessId: String,
        name: String,
        category: String,
        barcode: String?,
        baseUnit: String,
        sellingPrice: BigDecimal,
        purchaseCost: BigDecimal?,
        initialStock: BigDecimal,
        minStockThreshold: BigDecimal
    ): Result<ProductEntity> {
        return try {
            val request = CreateProductRequest(name, category, barcode, baseUnit, sellingPrice, purchaseCost, initialStock, minStockThreshold)
            val response = productApiService.createProduct(businessId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                val entity = ProductEntity(
                    id = dto.id,
                    businessId = dto.businessId,
                    name = dto.name,
                    category = dto.category,
                    barcode = dto.barcode,
                    baseUnit = dto.baseUnit,
                    sellingPrice = dto.sellingPrice,
                    purchaseCost = dto.purchaseCost,
                    currentStock = dto.currentStock,
                    minStockThreshold = dto.minStockThreshold,
                    isArchived = dto.isArchived,
                    updatedAt = dto.updatedAt
                )
                productDao.insertProduct(entity)
                Result.success(entity)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to create product"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        businessId: String,
        productId: String,
        name: String?,
        category: String?,
        barcode: String?,
        baseUnit: String?,
        sellingPrice: BigDecimal?,
        purchaseCost: BigDecimal?,
        minStockThreshold: BigDecimal?
    ): Result<ProductEntity> {
        return try {
            val request = UpdateProductRequest(name, category, barcode, baseUnit, sellingPrice, purchaseCost, minStockThreshold)
            val response = productApiService.updateProduct(businessId, productId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val dto = response.body()?.data ?: throw Exception("Invalid response")
                val entity = ProductEntity(
                    id = dto.id,
                    businessId = dto.businessId,
                    name = dto.name,
                    category = dto.category,
                    barcode = dto.barcode,
                    baseUnit = dto.baseUnit,
                    sellingPrice = dto.sellingPrice,
                    purchaseCost = dto.purchaseCost,
                    currentStock = dto.currentStock,
                    minStockThreshold = dto.minStockThreshold,
                    isArchived = dto.isArchived,
                    updatedAt = dto.updatedAt
                )
                productDao.insertProduct(entity)
                Result.success(entity)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to update product"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun archiveProduct(businessId: String, productId: String): Result<Unit> {
        return try {
            val response = productApiService.archiveProduct(businessId, productId)
            if (response.isSuccessful && response.body()?.success == true) {
                val existing = productDao.getProductById(productId)
                if (existing != null) {
                    productDao.insertProduct(existing.copy(isArchived = true))
                }
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to archive product"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
