package com.example.businessmanagement2.ui.auth

import com.example.businessmanagement2.data.remote.RegisterRequest
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthRequestTest {

    @Test
    fun registerRequest_fieldsMatchBackendDto() {
        val request = RegisterRequest(
            fullName = "Wilson Muriuki",
            email = "wilson@example.com",
            password = "password123"
        )

        assertEquals("Wilson Muriuki", request.fullName)
        assertEquals("wilson@example.com", request.email)
        assertEquals("password123", request.password)
    }
}
