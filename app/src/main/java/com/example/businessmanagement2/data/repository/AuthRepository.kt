package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.local.dao.BusinessDao
import com.example.businessmanagement2.data.local.dao.SyncDao
import com.example.businessmanagement2.data.local.dao.UserDao
import com.example.businessmanagement2.data.local.entity.UserEntity
import com.example.businessmanagement2.data.remote.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val authApiService: AuthApiService,
    private val userDao: UserDao,
    private val businessDao: BusinessDao,
    private val syncDao: SyncDao,
    private val tokenStorage: TokenStorage
) {
    val activeUserFlow: Flow<UserEntity?> = userDao.getActiveUserFlow()

    suspend fun getTotalUnsyncedCount(): Int = syncDao.getTotalUnsyncedCount()

    suspend fun isInactiveForFiveHours(): Boolean = tokenStorage.isInactiveForFiveHours()

    suspend fun updateActivityTimestamp() = tokenStorage.updateLastActivityTimestamp()

    init {
        CoroutineScope(Dispatchers.IO).launch {
            verifyAndRefreshSession()
        }
    }

    private suspend fun verifyAndRefreshSession() {
        val activeUser = userDao.getActiveUser()
        if (activeUser != null) {
            val token = tokenStorage.cachedAccessToken ?: tokenStorage.accessTokenFlow.first()
            if (!token.isNullOrBlank()) {
                try {
                    val response = authApiService.getCurrentUser("Bearer $token")
                    if (!response.isSuccessful || response.body()?.success != true) {
                        tokenStorage.clearTokens()
                        tokenStorage.clearActiveBusinessId()
                        userDao.clearActiveSessions()
                        businessDao.deleteAllBusinesses()
                    }
                } catch (e: Exception) {
                    // Offline fallback - allow active session
                }
            } else {
                tokenStorage.clearTokens()
                tokenStorage.clearActiveBusinessId()
                userDao.clearActiveSessions()
                businessDao.deleteAllBusinesses()
            }
        }
    }

    suspend fun login(email: String, password: String): Result<UserEntity> {
        return try {
            val response = authApiService.login(LoginRequest(email, password))
            if (response.isSuccessful && response.body()?.success == true) {
                val apiResponse = response.body()!!
                val authData = apiResponse.data ?: throw Exception("Invalid response data")

                tokenStorage.saveTokens(authData.accessToken, authData.refreshToken)
                tokenStorage.clearActiveBusinessId()
                businessDao.deleteAllBusinesses()

                userDao.clearActiveSessions()
                val userEntity = UserEntity(
                    id = authData.user.id,
                    fullName = authData.user.fullName,
                    email = authData.user.email,
                    emailVerified = authData.user.emailVerified,
                    isActiveSession = true
                )
                userDao.insertUser(userEntity)
                Result.success(userEntity)
            } else {
                val errorBody = response.errorBody()?.string()
                val errorMsg = response.body()?.message ?: errorBody ?: "Login failed"
                val finalMsg = if (response.code() == 403 && (errorMsg.contains("EMAIL_NOT_VERIFIED") || errorBody?.contains("EMAIL_NOT_VERIFIED") == true)) {
                    "EMAIL_NOT_VERIFIED: Please verify your email address before logging in."
                } else {
                    errorMsg
                }
                Result.failure(Exception(finalMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun register(fullName: String, email: String, password: String): Result<String> {
        return try {
            val response = authApiService.register(RegisterRequest(fullName, email, password))
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.message ?: "Account created successfully. You can now log in.")
            } else {
                Result.failure(Exception(response.body()?.message ?: "Registration failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyEmail(token: String): Result<String> {
        return try {
            val response = authApiService.verifyEmail(VerifyEmailRequest(token))
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.message ?: "Email verified successfully.")
            } else {
                Result.failure(Exception(response.body()?.message ?: "Verification failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resendVerification(email: String): Result<String> {
        return try {
            val response = authApiService.resendVerification(ResendVerificationRequest(email))
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.message ?: "Verification email sent.")
            } else {
                Result.failure(Exception(response.body()?.message ?: "Resend failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun forgotPassword(email: String): Result<String> {
        return try {
            val response = authApiService.forgotPassword(ForgotPasswordRequest(email))
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.message ?: "Password reset instructions sent.")
            } else {
                Result.failure(Exception(response.body()?.message ?: "Forgot password failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetPassword(token: String, newPassword: String): Result<String> {
        return try {
            val response = authApiService.resetPassword(ResetPasswordRequest(token, newPassword))
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.message ?: "Password reset successfully.")
            } else {
                Result.failure(Exception(response.body()?.message ?: "Password reset failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logout() {
        try {
            val refreshToken = tokenStorage.cachedRefreshToken ?: tokenStorage.refreshTokenFlow.first()
            if (!refreshToken.isNullOrBlank()) {
                authApiService.logout(LogoutRequest(refreshToken))
            }
            tokenStorage.clearTokens()
            tokenStorage.clearActiveBusinessId()
            userDao.clearActiveSessions()
            businessDao.deleteAllBusinesses()
        } catch (e: Exception) {
            tokenStorage.clearTokens()
            tokenStorage.clearActiveBusinessId()
            userDao.clearActiveSessions()
            businessDao.deleteAllBusinesses()
        }
    }
}
