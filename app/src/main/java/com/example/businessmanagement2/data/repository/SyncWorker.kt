package com.example.businessmanagement2.data.repository

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.businessmanagement2.data.local.TokenStorage
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val appContext = applicationContext
        val entryPoint = EntryPoints.get(appContext, SyncWorkerEntryPoint::class.java)
        val syncManager = entryPoint.syncManager()
        val tokenStorage = entryPoint.tokenStorage()

        val businessId = tokenStorage.getActiveBusinessId() ?: return Result.success()
        val success = syncManager.syncNow(businessId)
        return if (success) Result.success() else Result.retry()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SyncWorkerEntryPoint {
    fun syncManager(): SyncManager
    fun tokenStorage(): TokenStorage
}
