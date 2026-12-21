package com.example.businessmanagement2.data.remote

import retrofit2.Response
import retrofit2.http.*

data class CreateInvitationRequest(
    val email: String,
    val role: String = "EMPLOYEE",
    val permissions: Map<String, Boolean>? = null
)

data class AcceptInvitationRequest(
    val token: String
)

data class UpdateMemberRequest(
    val status: String? = null,
    val permissions: Map<String, Boolean>? = null
)

data class InvitationDto(
    val id: String,
    val businessId: String,
    val invitedEmail: String,
    val role: String,
    val expiresAt: String,
    val createdAt: String
)

data class TeamMemberDto(
    val userId: String,
    val fullName: String,
    val email: String,
    val role: String,
    val permissionsJson: String,
    val status: String,
    val joinedAt: String
)

interface EmployeeApiService {
    @POST("api/v1/businesses/{businessId}/invitations")
    suspend fun createInvitation(
        @Path("businessId") businessId: String,
        @Body request: CreateInvitationRequest
    ): Response<ApiResponse<Map<String, String>>>

    @GET("api/v1/businesses/{businessId}/invitations")
    suspend fun getInvitations(
        @Path("businessId") businessId: String
    ): Response<ApiResponse<List<InvitationDto>>>

    @DELETE("api/v1/businesses/{businessId}/invitations/{invitationId}")
    suspend fun revokeInvitation(
        @Path("businessId") businessId: String,
        @Path("invitationId") invitationId: String
    ): Response<ApiResponse<Unit>>

    @POST("api/v1/invitations/accept")
    suspend fun acceptInvitation(
        @Body request: AcceptInvitationRequest
    ): Response<ApiResponse<Unit>>

    @GET("api/v1/businesses/{businessId}/members")
    suspend fun getMembers(
        @Path("businessId") businessId: String
    ): Response<ApiResponse<List<TeamMemberDto>>>

    @PATCH("api/v1/businesses/{businessId}/members/{targetUserId}")
    suspend fun updateMember(
        @Path("businessId") businessId: String,
        @Path("targetUserId") targetUserId: String,
        @Body request: UpdateMemberRequest
    ): Response<ApiResponse<Unit>>
}
