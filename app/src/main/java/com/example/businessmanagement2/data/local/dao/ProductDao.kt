package com.example.businessmanagement2.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.businessmanagement2.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE businessId = :businessId AND isArchived = 0 ORDER BY name ASC")
    fun getActiveProductsFlow(businessId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE businessId = :businessId AND isArchived = 0")
    suspend fun getProductsForBusiness(businessId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE businessId = :businessId AND isArchived = 0 AND (name LIKE '%' || :search || '%' OR barcode LIKE '%' || :search || '%') ORDER BY name ASC")
    fun searchProductsFlow(businessId: String, search: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE businessId = :businessId AND isArchived = 0 AND currentStock <= minStockThreshold ORDER BY currentStock ASC")
    fun getLowStockProductsFlow(businessId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: String): ProductEntity?

    @Query("SELECT * FROM products WHERE barcode = :barcode AND businessId = :businessId AND isArchived = 0 LIMIT 1")
    suspend fun getProductByBarcode(businessId: String, barcode: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE businessId = :businessId")
    suspend fun deleteProductsForBusiness(businessId: String)
}
