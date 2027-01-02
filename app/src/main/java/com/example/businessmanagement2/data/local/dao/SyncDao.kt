package com.example.businessmanagement2.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.businessmanagement2.data.local.entity.SyncQueueEntity
import com.example.businessmanagement2.data.local.entity.SyncStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_queue WHERE businessId = :businessId ORDER BY createdAt ASC")
    fun getQueueFlow(businessId: String): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE businessId = :businessId AND status IN ('PENDING', 'FAILED', 'CONFLICT') ORDER BY CASE WHEN operationType = 'CREATE_PRODUCT' THEN 0 ELSE 1 END ASC, createdAt ASC")
    suspend fun getUnsyncedOperations(businessId: String): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status IN ('PENDING','SYNCING','FAILED','CONFLICT')")
    suspend fun getTotalUnsyncedCount(): Int

    @Query("SELECT * FROM sync_state WHERE businessId = :businessId LIMIT 1")
    fun getSyncStateFlow(businessId: String): Flow<SyncStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItem(item: SyncQueueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncState(state: SyncStateEntity)

    @Query("DELETE FROM sync_queue WHERE operationId = :operationId")
    suspend fun deleteQueueItem(operationId: String)
}
