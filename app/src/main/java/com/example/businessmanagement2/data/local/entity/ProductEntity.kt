package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey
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
    val updatedAt: String
)
