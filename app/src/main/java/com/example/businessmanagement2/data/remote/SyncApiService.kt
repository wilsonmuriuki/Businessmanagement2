package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*

data class SyncOperationItem(
    val operationId: String,
    val operationType: String,
    val occurredAt: String,
    val payload: Map<String, Any?>?
)

data class SyncPushRequest(
    val operations: List<SyncOperationItem>
)

data class SyncOperationResultDto(
    val operationId: String,
    val status: String, // APPLIED | DUPLICATE_REPLAY | CONFLICT | REJECTED
    val message: String?,
    val serverEntityId: String?,
    val warnings: List<String>?
)

data class SyncPullResponseDto(
    val products: List<ProductDto>,
    val sales: List<SaleDto>,
    val stockMovements: List<StockMovementDto>,
    val nextSyncCursor: String
)

interface SyncApiService {
    @POST("api/v1/businesses/{businessId}/sync/push")
    suspend fun pushSync(
        @Path("businessId") businessId: String,
        @Body request: SyncPushRequest
    ): Response<ApiResponse<List<SyncOperationResultDto>>>

    @GET("api/v1/businesses/{businessId}/sync/pull")
    suspend fun pullSync(
        @Path("businessId") businessId: String,
        @Query("since") since: String? = null,
        @Query("limit") limit: Int = 100
    ): Response<ApiResponse<SyncPullResponseDto>>
}
