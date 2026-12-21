package com.example.dukapos.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public class EmployeeDtos {
    public static class CreateInvitationRequest {
        @Email @NotBlank private String email;
        private String role = "EMPLOYEE";
        private Map<String, Boolean> permissions;

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public Map<String, Boolean> getPermissions() { return permissions; }
        public void setPermissions(Map<String, Boolean> permissions) { this.permissions = permissions; }
    }

    public static class AcceptInvitationRequest {
        @NotBlank private String token;

        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
    }

    public static class UpdateMemberRequest {
        private String status; // ACTIVE | SUSPENDED
        private Map<String, Boolean> permissions;

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Map<String, Boolean> getPermissions() { return permissions; }
        public void setPermissions(Map<String, Boolean> permissions) { this.permissions = permissions; }
    }

    public static class InvitationResponse {
        private UUID id;
        private UUID businessId;
        private String invitedEmail;
        private String role;
        private Instant expiresAt;
        private Instant createdAt;

        public InvitationResponse(UUID id, UUID businessId, String invitedEmail, String role, Instant expiresAt, Instant createdAt) {
            this.id = id;
            this.businessId = businessId;
            this.invitedEmail = invitedEmail;
            this.role = role;
            this.expiresAt = expiresAt;
            this.createdAt = createdAt;
        }

        public UUID getId() { return id; }
        public UUID getBusinessId() { return businessId; }
        public String getInvitedEmail() { return invitedEmail; }
        public String getRole() { return role; }
        public Instant getExpiresAt() { return expiresAt; }
        public Instant getCreatedAt() { return createdAt; }
    }

    public static class TeamMemberResponse {
        private UUID userId;
        private String fullName;
        private String email;
        private String role;
        private String permissionsJson;
        private String status;
        private Instant joinedAt;

        public TeamMemberResponse(UUID userId, String fullName, String email, String role, String permissionsJson, String status, Instant joinedAt) {
            this.userId = userId;
            this.fullName = fullName;
            this.email = email;
            this.role = role;
            this.permissionsJson = permissionsJson;
            this.status = status;
            this.joinedAt = joinedAt;
        }

        public UUID getUserId() { return userId; }
        public String getFullName() { return fullName; }
        public String getEmail() { return email; }
        public String getRole() { return role; }
        public String getPermissionsJson() { return permissionsJson; }
        public String getStatus() { return status; }
        public Instant getJoinedAt() { return joinedAt; }
    }
}
