package com.example.businessmanagement2.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.local.entity.SaleItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales WHERE businessId = :businessId ORDER BY soldAt DESC")
    fun getSalesFlow(businessId: String): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE businessId = :businessId ORDER BY soldAt DESC")
    suspend fun getSalesForBusiness(businessId: String): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :saleId")
    suspend fun getSaleById(saleId: String): SaleEntity?

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getSaleItems(saleId: String): List<SaleItemEntity>

    @Query("SELECT * FROM receipt_tenders WHERE saleId = :saleId")
    suspend fun getSaleTenders(saleId: String): List<ReceiptTenderEntity>

    @Query("SELECT * FROM receipt_tenders WHERE businessId = :businessId")
    suspend fun getTendersForBusiness(businessId: String): List<ReceiptTenderEntity>

    @Query("SELECT * FROM receipt_tenders WHERE businessId = :businessId")
    fun getTendersFlow(businessId: String): Flow<List<ReceiptTenderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceiptTenders(tenders: List<ReceiptTenderEntity>)

    @Query("SELECT * FROM sales WHERE businessId = :businessId AND status = 'PARKED' ORDER BY soldAt DESC")
    fun getParkedSalesFlow(businessId: String): Flow<List<SaleEntity>>

    @Query("DELETE FROM sales WHERE id = :saleId")
    suspend fun deleteSale(saleId: String)

    @Query("DELETE FROM sale_items WHERE saleId = :saleId")
    suspend fun deleteSaleItems(saleId: String)

    @Query("DELETE FROM sales WHERE businessId = :businessId")
    suspend fun deleteSalesForBusiness(businessId: String)
}
