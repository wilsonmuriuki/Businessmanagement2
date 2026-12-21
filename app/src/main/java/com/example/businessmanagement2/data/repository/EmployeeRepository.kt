package com.example.businessmanagement2.data.repository

import com.example.businessmanagement2.data.local.TokenStorage
import com.example.businessmanagement2.data.remote.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EmployeeRepository @Inject constructor(
    private val employeeApiService: EmployeeApiService,
    private val tokenStorage: TokenStorage
) {
    suspend fun createInvitation(businessId: String, email: String, permissions: Map<String, Boolean>): Result<String?> {
        return try {
            val request = CreateInvitationRequest(email, "EMPLOYEE", permissions)
            val response = employeeApiService.createInvitation(businessId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                val devToken = response.body()?.data?.get("devInviteToken")
                Result.success(devToken)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to create invitation"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getInvitations(businessId: String): Result<List<InvitationDto>> {
        return try {
            val response = employeeApiService.getInvitations(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: emptyList())
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch invitations"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun revokeInvitation(businessId: String, invitationId: String): Result<Unit> {
        return try {
            val response = employeeApiService.revokeInvitation(businessId, invitationId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to revoke invitation"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun acceptInvitation(token: String): Result<Unit> {
        return try {
            val response = employeeApiService.acceptInvitation(AcceptInvitationRequest(token))
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to accept invitation"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getMembers(businessId: String): Result<List<TeamMemberDto>> {
        return try {
            val response = employeeApiService.getMembers(businessId)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data ?: emptyList())
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to fetch members"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMember(businessId: String, targetUserId: String, status: String?, permissions: Map<String, Boolean>?): Result<Unit> {
        return try {
            val request = UpdateMemberRequest(status, permissions)
            val response = employeeApiService.updateMember(businessId, targetUserId, request)
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Failed to update member"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
