package com.example.businessmanagement2.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal

@Entity(tableName = "receipt_tenders")
data class ReceiptTenderEntity(
    @PrimaryKey
    val id: String,
    val saleId: String,
    val businessId: String,
    val tenderType: String, // CASH, MPESA_TILL
    val amount: BigDecimal,
    val mpesaReceiptCode: String? = null,
    val senderName: String? = null,
    val mpesaTimestamp: String? = null,
    val createdAt: String
)
