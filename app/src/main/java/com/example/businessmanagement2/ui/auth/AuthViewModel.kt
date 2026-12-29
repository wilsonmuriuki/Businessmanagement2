package com.example.businessmanagement2.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.businessmanagement2.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    val authState: StateFlow<AuthState> = authRepository.activeUserFlow
        .map { user ->
            if (user != null && user.isActiveSession) {
                AuthState.Authenticated(user)
            } else {
                AuthState.Unauthenticated
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AuthState.Loading
        )

    private val _isLockedOffline = MutableStateFlow(false)
    val isLockedOffline: StateFlow<Boolean> = _isLockedOffline.asStateFlow()

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun checkInactivity(isOnline: Boolean) {
        viewModelScope.launch {
            if (authRepository.isInactiveForFiveHours()) {
                if (isOnline) {
                    authRepository.logout()
                } else {
                    _isLockedOffline.value = true
                }
            } else {
                authRepository.updateActivityTimestamp()
            }
        }
    }

    fun updateActivity() {
        viewModelScope.launch {
            authRepository.updateActivityTimestamp()
        }
    }

    fun unlockOffline() {
        _isLockedOffline.value = false
        viewModelScope.launch {
            authRepository.updateActivityTimestamp()
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authRepository.login(email, password)
            if (result.isSuccess) {
                _uiState.value = AuthUiState.Success("Login successful")
            } else {
                _uiState.value = AuthUiState.Error(result.exceptionOrNull()?.message ?: "Login failed")
            }
        }
    }

    fun register(fullName: String, email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authRepository.register(fullName, email, password)
            if (result.isSuccess) {
                _uiState.value = AuthUiState.Success(result.getOrNull() ?: "Registered successfully")
            } else {
                _uiState.value = AuthUiState.Error(result.exceptionOrNull()?.message ?: "Registration failed")
            }
        }
    }

    suspend fun getUnsyncedCount(): Int {
        return authRepository.getTotalUnsyncedCount()
    }

    fun verifyEmail(token: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authRepository.verifyEmail(token)
            if (result.isSuccess) {
                _uiState.value = AuthUiState.Success(result.getOrNull() ?: "Email verified")
            } else {
                _uiState.value = AuthUiState.Error(result.exceptionOrNull()?.message ?: "Verification failed")
            }
        }
    }

    fun resendVerification(email: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authRepository.resendVerification(email)
            if (result.isSuccess) {
                _uiState.value = AuthUiState.Success(result.getOrNull() ?: "Verification email sent.")
            } else {
                _uiState.value = AuthUiState.Error(result.exceptionOrNull()?.message ?: "Failed to resend verification email")
            }
        }
    }

    fun forgotPassword(email: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authRepository.forgotPassword(email)
            if (result.isSuccess) {
                _uiState.value = AuthUiState.Success(result.getOrNull() ?: "Reset instructions sent")
            } else {
                _uiState.value = AuthUiState.Error(result.exceptionOrNull()?.message ?: "Request failed")
            }
        }
    }

    fun resetPassword(token: String, newPassword: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authRepository.resetPassword(token, newPassword)
            if (result.isSuccess) {
                _uiState.value = AuthUiState.Success(result.getOrNull() ?: "Password reset successful")
            } else {
                _uiState.value = AuthUiState.Error(result.exceptionOrNull()?.message ?: "Password reset failed")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Idle
            _isLockedOffline.value = false
            authRepository.logout()
        }
    }

    fun resetState() {
        _uiState.value = AuthUiState.Idle
    }
}

sealed interface AuthUiState {
    object Idle : AuthUiState
    object Loading : AuthUiState
    data class Success(val message: String) : AuthUiState
    data class Error(val message: String) : AuthUiState
}
