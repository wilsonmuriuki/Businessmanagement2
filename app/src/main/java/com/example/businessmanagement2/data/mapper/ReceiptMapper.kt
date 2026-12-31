package com.example.businessmanagement2.data.mapper

import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.local.entity.SaleItemEntity
import com.example.businessmanagement2.data.local.entity.ReceiptTenderEntity
import com.example.businessmanagement2.data.remote.SaleDto
import com.example.businessmanagement2.data.model.*

object ReceiptMapper {
    fun fromLocal(
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        tenders: List<ReceiptTenderEntity>,
        isSynced: Boolean = true
    ): ReceiptUiModel {
        return ReceiptUiModel(
            id = sale.id,
            receiptNumber = sale.receiptNumber,
            totalAmount = sale.totalAmount,
            soldAt = sale.soldAt,
            paymentMethod = sale.paymentMethod,
            status = sale.status,
            syncStatus = if (isSynced) SyncStatus.SYNCED else SyncStatus.PENDING,
            itemsCount = items.size,
            items = items.map {
                ReceiptItemUiModel(
                    productName = it.productNameSnapshot,
                    quantity = it.inputQuantity,
                    unit = it.inputUnit,
                    lineTotal = it.lineTotal
                )
            },
            tenders = tenders.map {
                ReceiptTenderUiModel(
                    tenderType = it.tenderType,
                    amount = it.amount,
                    mpesaReceiptCode = it.mpesaReceiptCode
                )
            }
        )
    }

    fun fromRemote(dto: SaleDto): ReceiptUiModel {
        return ReceiptUiModel(
            id = dto.id,
            receiptNumber = dto.receiptNumber,
            totalAmount = dto.totalAmount,
            soldAt = dto.soldAt,
            paymentMethod = dto.paymentMethod,
            status = dto.status ?: "PAID",
            syncStatus = SyncStatus.SYNCED,
            itemsCount = dto.items.size,
            items = dto.items.map {
                ReceiptItemUiModel(
                    productName = it.productNameSnapshot,
                    quantity = it.inputQuantity,
                    unit = it.inputUnit,
                    lineTotal = it.lineTotal
                )
            },
            tenders = dto.tenders?.map {
                ReceiptTenderUiModel(
                    tenderType = it.tenderType,
                    amount = it.amount,
                    mpesaReceiptCode = it.mpesaReceiptCode
                )
            } ?: emptyList()
        )
    }
}
