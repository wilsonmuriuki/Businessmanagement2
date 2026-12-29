package com.example.businessmanagement2

import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.*

class IsoTimestampParserTest {

    private fun parseIsoTimestamp(isoStr: String): Date? {
        if (isoStr.isBlank()) return null
        return try {
            val normalized = if (isoStr.contains(".")) {
                val parts = isoStr.split(".")
                val datePart = parts[0]
                val rest = parts[1]
                val tzChar = rest.find { it == 'Z' || it == '+' || it == '-' } ?: 'Z'
                val fracNumStr = rest.takeWhile { it.isDigit() }
                val millisStr = if (fracNumStr.length >= 3) fracNumStr.substring(0, 3) else fracNumStr.padEnd(3, '0')
                "$datePart.$millisStr$tzChar"
            } else {
                isoStr
            }
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            fmt.parse(normalized)
        } catch (e: Exception) {
            try {
                val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                fmt.parse(isoStr.replace(Regex("\\.\\d+"), ""))
            } catch (ex: Exception) {
                null
            }
        }
    }

    @Test
    fun testParseZeroDecimalPlaces() {
        val date = parseIsoTimestamp("2026-12-19T09:29:01Z")
        assertNotNull(date)
    }

    @Test
    fun testParseThreeDecimalPlaces() {
        val date = parseIsoTimestamp("2026-12-19T09:29:01.123Z")
        assertNotNull(date)
    }

    @Test
    fun testParseSixDecimalPlaces() {
        val date = parseIsoTimestamp("2026-12-19T09:29:01.000699Z")
        assertNotNull(date)
    }

    @Test
    fun testParseNineDecimalPlaces() {
        val date = parseIsoTimestamp("2026-12-19T09:29:01.123456789Z")
        assertNotNull(date)
    }
}
