package com.example.businessmanagement2.util

import java.text.SimpleDateFormat
import java.util.*

object TimeFormatting {
    val NAIROBI_TIMEZONE: TimeZone = TimeZone.getTimeZone("Africa/Nairobi")

    fun parseIsoTimestamp(isoStr: String): Date? {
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

    fun formatLocalTransactionTime(isoStr: String): String {
        val date = parseIsoTimestamp(isoStr) ?: return isoStr.take(16).replace("T", " ")
        val outputFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH).apply {
            timeZone = NAIROBI_TIMEZONE
        }
        return outputFmt.format(date)
    }

    fun formatDateKeyInNairobi(isoStr: String): String {
        val date = parseIsoTimestamp(isoStr) ?: return "Other"
        val outputFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = NAIROBI_TIMEZONE
        }
        return outputFmt.format(date)
    }

    fun formatDateHeaderInNairobi(isoStr: String): String {
        val date = parseIsoTimestamp(isoStr) ?: return "Other"
        val outputFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH).apply {
            timeZone = NAIROBI_TIMEZONE
        }
        return outputFmt.format(date)
    }

    fun guardFutureTimestamp(isoStr: String): String {
        val date = parseIsoTimestamp(isoStr) ?: return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
        val now = Date()
        if (date.time > now.time + 86400000L) {
            return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(now)
        }
        return isoStr
    }
}
