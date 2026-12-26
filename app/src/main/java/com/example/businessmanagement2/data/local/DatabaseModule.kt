package com.example.businessmanagement2.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.businessmanagement2.data.local.dao.BusinessDao
import com.example.businessmanagement2.data.local.dao.ProductDao
import com.example.businessmanagement2.data.local.dao.SaleDao
import com.example.businessmanagement2.data.local.dao.StockMovementDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.local.dao.UserDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE businesses ADD COLUMN tillNumber TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE sales ADD COLUMN paidTotal TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE sales ADD COLUMN status TEXT NOT NULL DEFAULT 'PAID'")
        db.execSQL("ALTER TABLE sales ADD COLUMN mpesaReceiptCode TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE sales ADD COLUMN senderName TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE sales ADD COLUMN mpesaTimestamp TEXT DEFAULT NULL")
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `receipt_tenders` (
                `id` TEXT NOT NULL,
                `saleId` TEXT NOT NULL,
                `businessId` TEXT NOT NULL,
                `tenderType` TEXT NOT NULL,
                `amount` TEXT NOT NULL,
                `mpesaReceiptCode` TEXT DEFAULT NULL,
                `senderName` TEXT DEFAULT NULL,
                `mpesaTimestamp` TEXT DEFAULT NULL,
                `createdAt` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
        """.trimIndent())
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE businesses ADD COLUMN mpesaStoreNumber TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE businesses ADD COLUMN mpesaTillNumber TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE businesses ADD COLUMN mpesaC2bStatus TEXT NOT NULL DEFAULT 'NOT_CONFIGURED'")
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(MIGRATION_7_8, MIGRATION_8_9)
            .build()
    }

    @Provides
    @Singleton
    fun provideUserDao(database: AppDatabase): UserDao {
        return database.userDao()
    }

    @Provides
    @Singleton
    fun provideBusinessDao(database: AppDatabase): BusinessDao {
        return database.businessDao()
    }

    @Provides
    @Singleton
    fun provideProductDao(database: AppDatabase): ProductDao {
        return database.productDao()
    }

    @Provides
    @Singleton
    fun provideStockMovementDao(database: AppDatabase): StockMovementDao {
        return database.stockMovementDao()
    }

    @Provides
    @Singleton
    fun provideSaleDao(database: AppDatabase): SaleDao {
        return database.saleDao()
    }

    @Provides
    @Singleton
    fun provideSyncDao(database: AppDatabase): SyncDao {
        return database.syncDao()
    }
}
