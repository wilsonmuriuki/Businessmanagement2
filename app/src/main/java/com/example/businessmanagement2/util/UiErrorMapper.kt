package com.example.businessmanagement2.util

import java.io.IOException

object UiErrorMapper {
    fun mapThrowable(throwable: Throwable?): String {
        if (throwable == null) return "An unexpected error occurred. Please try again."
        if (throwable is IOException) {
            return "Network connection unavailable. Please check your internet connection."
        }
        return mapMessage(throwable.message)
    }

    fun mapMessage(rawMessage: String?): String {
        if (rawMessage.isNullOrBlank()) return "An unexpected error occurred. Please try again."

        val lower = rawMessage.lowercase()

        return when {
            rawMessage.contains("EMAIL_NOT_VERIFIED") ->
                "Please verify your email address before logging in."
            rawMessage.contains("Invalid email or password") || lower.contains("invalid email") || lower.contains("bad credentials") || lower.contains("incorrect email") ->
                "Incorrect email or password. Please try again."
            rawMessage.contains("PAYMENT_REQUIRED") || lower.contains("payment required") || lower.contains("pending_payment") ->
                "Your shop subscription needs renewal to continue online billing actions. Pay via M-Pesa below to activate."
            lower.contains("unable to resolve host") || lower.contains("connectexception") || lower.contains("timeout") || lower.contains("failed to connect") ->
                "Network connection unavailable. Please check your internet connection."
            lower.contains("already exists") || lower.contains("already registered") ->
                "An account with this email address already exists."
            lower.contains("too many requests") || lower.contains("429") ->
                "Too many requests. Please wait a moment and try again."
            rawMessage.startsWith("{") && rawMessage.endsWith("}") ->
                "An error occurred while communicating with the server. Please try again."
            else -> rawMessage
        }
    }
}
