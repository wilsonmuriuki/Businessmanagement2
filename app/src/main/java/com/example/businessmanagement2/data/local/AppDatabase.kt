package com.example.businessmanagement2.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.businessmanagement2.data.local.dao.BusinessDao
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.dao.StockMovementDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.local.dao.UserDao
import com.example.businessmanagement2.data.local.entity.BusinessEntity
import com.example.businessmanagement2.data.local.entity.ProductEntity
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.local.entity.SaleItemEntity
import com.example.businessmanagement2.data.local.entity.StockMovementEntity
import com.example.businessmanagement2.data.local.entity.SyncMetaEntity
import com.example.businessmanagement2.data.local.entity.SyncQueueEntity
import com.example.businessmanagement2.data.local.entity.SyncStateEntity
import com.example.businessmanagement2.data.local.entity.UserEntity

@Database(entities = [SyncMetaEntity::class, UserEntity::class, BusinessEntity::class, ProductEntity::class, StockMovementEntity::class, SaleEntity::class, SaleItemEntity::class, ReceiptTenderEntity::class, SyncQueueEntity::class, SyncStateEntity::class], version = 8, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun businessDao(): BusinessDao
    abstract fun productDao(): ProductDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun saleDao(): SaleDao
    abstract fun syncDao(): SyncDao

    companion object {
        const val DATABASE_NAME = "business_management.db"
    }
}
