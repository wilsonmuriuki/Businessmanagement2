package com.example.businessmanagement2

import com.example.businessmanagement2.data.local.entity.SaleEntity
import com.example.businessmanagement2.data.mapper.ReceiptMapper
import com.example.businessmanagement2.data.model.SyncStatus
import com.example.businessmanagement2.util.TimeFormatting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.math.BigDecimal

class ReceiptAndNairobiTimeTest {

    @Test
    fun testNairobiDateFormattingAndParsing() {
        val isoTimestamp = "2026-03-30T21:30:00.000Z"
        val dateKey = TimeFormatting.formatDateKeyInNairobi(isoTimestamp)
        assertNotNull(dateKey)
        val header = TimeFormatting.formatDateHeaderInNairobi(isoTimestamp)
        assertNotNull(header)
    }

    @Test
    fun testReceiptMappingAndDeduplication() {
        val sale = SaleEntity(
            id = "sale_1",
            businessId = "biz_1",
            receiptNumber = "REC-001",
            recordedByUserId = "user_1",
            subtotalAmount = BigDecimal("100.00"),
            discountAmount = BigDecimal.ZERO,
            totalAmount = BigDecimal("100.00"),
            totalCost = BigDecimal("50.00"),
            grossProfit = BigDecimal("50.00"),
            paymentMethod = "CASH",
            notes = null,
            soldAt = "2026-03-30T10:00:00Z",
            status = "COMPLETED"
        )

        val receipt = ReceiptMapper.fromLocal(sale, emptyList(), emptyList(), isSynced = true)
        assertEquals("REC-001", receipt.receiptNumber)
        assertEquals(SyncStatus.SYNCED, receipt.syncStatus)

        val receipts = listOf(receipt, receipt)
        val deduplicated = receipts.distinctBy { it.id }
        assertEquals(1, deduplicated.size)
    }
}
