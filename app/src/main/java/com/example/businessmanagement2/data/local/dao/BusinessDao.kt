package com.example.businessmanagement2.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.businessmanagement2.data.local.entity.BusinessEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessDao {
    @Query("SELECT * FROM businesses")
    fun getAllBusinessesFlow(): Flow<List<BusinessEntity>>

    @Query("SELECT * FROM businesses WHERE id = :id LIMIT 1")
    suspend fun getBusinessById(id: String): BusinessEntity?

    @Query("SELECT * FROM businesses WHERE isActiveBusiness = 1 LIMIT 1")
    fun getActiveBusinessFlow(): Flow<BusinessEntity?>

    @Query("SELECT * FROM businesses WHERE isActiveBusiness = 1 LIMIT 1")
    suspend fun getActiveBusiness(): BusinessEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBusinesses(businesses: List<BusinessEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBusiness(business: BusinessEntity)

    @Query("UPDATE businesses SET isActiveBusiness = 0")
    suspend fun clearActiveBusinesses()

    @Query("UPDATE businesses SET isActiveBusiness = (id = :businessId)")
    suspend fun setActiveBusiness(businessId: String)

    @Query("DELETE FROM businesses")
    suspend fun deleteAllBusinesses()
}
