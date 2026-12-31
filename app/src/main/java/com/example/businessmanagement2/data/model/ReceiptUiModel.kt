package com.example.businessmanagement2.data.model

import java.math.BigDecimal

data class ReceiptUiModel(
    val id: String,
    val receiptNumber: String,
    val totalAmount: BigDecimal,
    val soldAt: String,
    val paymentMethod: String,
    val status: String,
    val syncStatus: SyncStatus,
    val itemsCount: Int,
    val items: List<ReceiptItemUiModel>,
    val tenders: List<ReceiptTenderUiModel>
)

data class ReceiptItemUiModel(
    val productName: String,
    val quantity: BigDecimal,
    val unit: String,
    val lineTotal: BigDecimal
)

data class ReceiptTenderUiModel(
    val tenderType: String,
    val amount: BigDecimal,
    val mpesaReceiptCode: String?
)

enum class SyncStatus {
    SYNCED, PENDING, FAILED
}
