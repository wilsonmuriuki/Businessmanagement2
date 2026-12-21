package com.example.businessmanagement2.ui.auth

import com.example.businessmanagement2.data.local.entity.UserEntity

sealed interface AuthState {
    object Loading : AuthState
    object Unauthenticated : AuthState
    data class Authenticated(val user: UserEntity) : AuthState
}
