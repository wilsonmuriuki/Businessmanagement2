package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(tableName = "sale_items")
data class SaleItemEntity(
    @PrimaryKey
    val id: String,
    val saleId: String,
    val businessId: String,
    val productId: String,
    val productNameSnapshot: String,
    val baseUnitSnapshot: String,
    val inputQuantity: BigDecimal,
    val inputUnit: String,
    val baseQuantity: BigDecimal,
    val unitSellingPrice: BigDecimal,
    val unitPurchaseCost: BigDecimal?,
    val lineDiscount: BigDecimal,
    val lineTotal: BigDecimal,
    val lineCost: BigDecimal?,
    val lineProfit: BigDecimal?
)
