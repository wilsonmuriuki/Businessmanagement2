package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*
import java.math.BigDecimal
import java.util.UUID

data class CreateProductRequest(
    val id: UUID? = null,
    val clientOperationId: UUID? = null,
    val name: String,
    val category: String,
    val barcode: String? = null,
    val baseUnit: String = "UNIT",
    val sellingPrice: BigDecimal,
    val purchaseCost: BigDecimal? = null,
    val initialStock: BigDecimal = BigDecimal.ZERO,
    val minStockThreshold: BigDecimal = BigDecimal.ZERO
)

data class UpdateProductRequest(
    val name: String? = null,
    val category: String? = null,
    val barcode: String? = null,
    val baseUnit: String? = null,
    val sellingPrice: BigDecimal? = null,
    val purchaseCost: BigDecimal? = null,
    val minStockThreshold: BigDecimal? = null
)

data class ProductDto(
    val id: String,
    val businessId: String,
    val name: String,
    val category: String,
    val barcode: String?,
    val baseUnit: String,
    val sellingPrice: BigDecimal,
    val purchaseCost: BigDecimal?,
    val currentStock: BigDecimal,
    val minStockThreshold: BigDecimal,
    val isArchived: Boolean,
    val createdAt: String,
    val updatedAt: String
)

interface ProductApiService {
    @POST("api/v1/businesses/{businessId}/products")
    suspend fun createProduct(
        @Path("businessId") businessId: String,
        @Body request: CreateProductRequest
    ): Response<ApiResponse<ProductDto>>

    @GET("api/v1/businesses/{businessId}/products")
    suspend fun getProducts(
        @Path("businessId") businessId: String,
        @Query("search") search: String? = null,
        @Query("category") category: String? = null,
        @Query("lowStockOnly") lowStockOnly: Boolean? = null,
        @Query("includeArchived") includeArchived: Boolean? = null
    ): Response<ApiResponse<List<ProductDto>>>

    @GET("api/v1/businesses/{businessId}/products/{productId}")
    suspend fun getProductById(
        @Path("businessId") businessId: String,
        @Path("productId") productId: String
    ): Response<ApiResponse<ProductDto>>

    @GET("api/v1/businesses/{businessId}/products/by-barcode/{barcode}")
    suspend fun getProductByBarcode(
        @Path("businessId") businessId: String,
        @Path("barcode") barcode: String
    ): Response<ApiResponse<ProductDto>>

    @PATCH("api/v1/businesses/{businessId}/products/{productId}")
    suspend fun updateProduct(
        @Path("businessId") businessId: String,
        @Path("productId") productId: String,
        @Body request: UpdateProductRequest
    ): Response<ApiResponse<ProductDto>>

    @DELETE("api/v1/businesses/{businessId}/products/{productId}")
    suspend fun archiveProduct(
        @Path("businessId") businessId: String,
        @Path("productId") productId: String
    ): Response<ApiResponse<Unit>>
}
