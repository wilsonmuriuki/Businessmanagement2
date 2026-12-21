package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey
    val businessId: String,
    val lastSyncedAt: String?,
    val lastSyncAttemptAt: String?,
    val lastSyncError: String?
)
