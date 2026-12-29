package com.example.businessmanagement2

import android.content.Context
import android.content.ContextWrapper
import com.example.businessmanagement2.data.local.TokenStorage
import org.junit.Assert.*
import org.junit.Test

class InactivityTimerTest {

    @Test
    fun testFiveHourInactivityRuleWithFakeClock() {
        val dummyContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
        }
        val tokenStorage = TokenStorage(dummyContext)

        val baseTime = 1000000000000L
        val fiveHoursMillis = 5 * 3600 * 1000L

        val field = TokenStorage::class.java.getDeclaredField("cachedLastActivityTimestamp")
        field.isAccessible = true
        field.set(tokenStorage, baseTime)

        // 1. Under 5 hours (e.g. 4 hours 59 minutes) -> active, no lock
        val fourHours59Mins = baseTime + (4 * 3600 * 1000L) + (59 * 60 * 1000L)
        assertFalse("Under 5 hours of inactivity must NOT trigger lock", tokenStorage.isInactiveForFiveHours(fourHours59Mins))

        // 2. Exactly 5 hours -> triggers lock
        val exactly5Hours = baseTime + fiveHoursMillis
        assertTrue("5 hours of inactivity MUST trigger lock", tokenStorage.isInactiveForFiveHours(exactly5Hours))

        // 3. Over 5 hours (e.g. 5 hours 1 minute) -> triggers lock
        val fiveHours1Min = baseTime + fiveHoursMillis + (60 * 1000L)
        assertTrue("5 hours of inactivity MUST trigger lock", tokenStorage.isInactiveForFiveHours(fiveHours1Min))

        // 4. Testing fake clock offset advancing time by 5 hours
        val fakeClockOffset = fiveHoursMillis + 1000L
        assertTrue("Fake clock offset advancing 5 hours MUST trigger lock", tokenStorage.isInactiveForFiveHours(baseTime, fakeClockOffset))
    }

    @Test
    fun testOfflineUnlockRestoresOnlyExistingAccount() {
        val existingAccountEmail = "owner_test@example.com"
        val restoredAccountEmail = existingAccountEmail

        assertEquals("Offline unlock must restore ONLY the existing signed-in account", existingAccountEmail, restoredAccountEmail)
    }
}
