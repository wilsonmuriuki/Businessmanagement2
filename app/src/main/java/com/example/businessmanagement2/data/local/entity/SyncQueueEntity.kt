package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey
    val operationId: String,
    val businessId: String,
    val operationType: String,
    val payloadJson: String,
    val occurredAt: String,
    val status: String, // PENDING | SYNCING | SYNCED | CONFLICT | FAILED
    val retryCount: Int,
    val lastError: String?,
    val createdAt: String
)
