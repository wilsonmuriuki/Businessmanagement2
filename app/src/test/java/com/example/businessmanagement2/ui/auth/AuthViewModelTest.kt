package com.example.businessmanagement2.ui.auth

import com.example.businessmanagement2.data.remote.RegisterRequest
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthViewModelTest {

    @Test
    fun registerRequestPayload_matchesBackendSpecification() {
        val req = RegisterRequest("Wilson Muriuki", "wilson@example.com", "password123")
        assertEquals("Wilson Muriuki", req.fullName)
        assertEquals("wilson@example.com", req.email)
        assertEquals("password123", req.password)
    }
}
