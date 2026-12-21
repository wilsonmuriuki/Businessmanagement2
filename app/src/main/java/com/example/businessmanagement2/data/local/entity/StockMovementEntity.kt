package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(tableName = "stock_movements")
data class StockMovementEntity(
    @PrimaryKey
    val id: String,
    val businessId: String,
    val productId: String,
    val productName: String,
    val movementType: String,
    val inputQuantity: BigDecimal,
    val inputUnit: String,
    val baseQuantityDelta: BigDecimal,
    val previousStock: BigDecimal,
    val resultingStock: BigDecimal,
    val unitCost: BigDecimal?,
    val reason: String?,
    val actorName: String,
    val occurredAt: String
)
