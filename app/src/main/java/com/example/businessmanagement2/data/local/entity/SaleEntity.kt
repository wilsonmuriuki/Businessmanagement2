package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey
    val id: String,
    val businessId: String,
    val receiptNumber: String,
    val recordedByUserId: String,
    val subtotalAmount: BigDecimal,
    val discountAmount: BigDecimal,
    val totalAmount: BigDecimal,
    val totalCost: BigDecimal?,
    val grossProfit: BigDecimal?,
    val paymentMethod: String,
    val notes: String?,
    val soldAt: String,
    val paidTotal: BigDecimal? = null,
    val status: String = "PAID",
    val mpesaReceiptCode: String? = null,
    val senderName: String? = null,
    val mpesaTimestamp: String? = null
)
