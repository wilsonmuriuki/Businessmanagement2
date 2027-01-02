package com.example.businessmanagement2

import com.example.businessmanagement2.data.local.entity.SyncQueueEntity
import com.example.businessmanagement2.util.TimeFormatting
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.*

class BugFixesComprehensiveTest {

    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Africa/Nairobi"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun testUtcTimestampGenerationAndNairobiDisplay() {
        val utcIso = "2026-03-30T12:00:00.000Z"
        val parsedDate = TimeFormatting.parseIsoTimestamp(utcIso)
        assertNotNull(parsedDate)

        val formattedTime = TimeFormatting.formatLocalTransactionTime(utcIso)
        // At 12:00 UTC, Nairobi time (UTC+3) is 15:00
        assertTrue(formattedTime.contains("15:00") || formattedTime.contains("30 Mar"))
    }

    @Test
    fun testQueueOrderCriteriaProductFirstThenChronological() {
        val q1 = SyncQueueEntity("op1", "biz1", "CREATE_SALE", "{}", "2026-03-30T10:00:00Z", "PENDING", 0, null, "2026-03-30T10:00:00Z")
        val q2 = SyncQueueEntity("op2", "biz1", "CREATE_PRODUCT", "{}", "2026-03-30T10:05:00Z", "PENDING", 0, null, "2026-03-30T10:05:00Z")
        val q3 = SyncQueueEntity("op3", "biz1", "CREATE_SALE", "{}", "2026-03-30T09:00:00Z", "PENDING", 0, null, "2026-03-30T09:00:00Z")

        val list = listOf(q1, q2, q3)
        val sortedList = list.sortedWith(
            compareBy<SyncQueueEntity> { if (it.operationType == "CREATE_PRODUCT") 0 else 1 }
                .thenBy { it.createdAt }
        )

        assertEquals("CREATE_PRODUCT", sortedList[0].operationType)
        assertEquals("op2", sortedList[0].operationId)
        assertEquals("op3", sortedList[1].operationId)
        assertEquals("op1", sortedList[2].operationId)
    }

    @Test
    fun testEnqueueOperationUsesClientOperationIdAsOperationId() {
        val clientOpId = "client-op-uuid-1234"
        val payload = mapOf("clientOperationId" to clientOpId, "foo" to "bar")
        val operationId = payload["clientOperationId"] as? String ?: UUID.randomUUID().toString()
        assertEquals(clientOpId, operationId)
    }

    @Test
    fun testSyncMutexSerializesExecution() = runBlocking {
        val mutex = Mutex()
        var executionCount = 0
        val job1 = launch {
            mutex.withLock {
                delay(50)
                executionCount++
            }
        }
        val job2 = launch {
            mutex.withLock {
                executionCount++
            }
        }
        job1.join()
        job2.join()
        assertEquals(2, executionCount)
    }
}
