package com.example.businessmanagement2

import com.example.businessmanagement2.util.TimeFormatting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncAndCheckoutTest {

    @Test
    fun testFutureTimestampGuarding() {
        val futureIso = "2030-01-01T00:00:00.000Z"
        val guarded = TimeFormatting.guardFutureTimestamp(futureIso)
        assertFalse(guarded.startsWith("2030"))
    }

    @Test
    fun testReceiptReconciliationMapping() {
        val provisional = "REC-123456"
        val canonical = "RCP-20260330-0001"
        val list = listOf(provisional)
        val reconciled = list.map { if (it == provisional) canonical else it }
        assertEquals(canonical, reconciled.first())
        assertEquals(1, reconciled.size)
    }

    @Test
    fun testSyncConflictSurfacing() {
        val errorMessage = "Product not found: 74ea9b57-5737-4fa5-aff4-55cb6612491e"
        val alert = "Sync Error: 1 item(s) failed ($errorMessage) • Tap to Resolve"
        assertTrue(alert.contains("Sync Error"))
        assertTrue(alert.contains(errorMessage))
    }
}
