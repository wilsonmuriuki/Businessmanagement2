package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.EmployeeDtos.*;
import com.example.dukapos.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @PostMapping("/api/v1/businesses/{businessId}/invitations")
    public ResponseEntity<ApiResponse<Map<String, String>>> createInvitation(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody CreateInvitationRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        String tokenOrMsg = employeeService.createInvitation(businessId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Invitation created successfully", Map.of("devInviteToken", tokenOrMsg)));
    }

    @GetMapping("/api/v1/businesses/{businessId}/invitations")
    public ResponseEntity<ApiResponse<List<InvitationResponse>>> getInvitations(
            Authentication authentication,
            @PathVariable UUID businessId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<InvitationResponse> list = employeeService.getInvitations(businessId, userId);
        return ResponseEntity.ok(ApiResponse.success("Invitations fetched successfully", list));
    }

    @DeleteMapping("/api/v1/businesses/{businessId}/invitations/{invitationId}")
    public ResponseEntity<ApiResponse<Void>> revokeInvitation(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable UUID invitationId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        employeeService.revokeInvitation(businessId, invitationId, userId);
        return ResponseEntity.ok(ApiResponse.success("Invitation revoked successfully", null));
    }

    @PostMapping("/api/v1/invitations/accept")
    public ResponseEntity<ApiResponse<Void>> acceptInvitation(
            Authentication authentication,
            @Valid @RequestBody AcceptInvitationRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        employeeService.acceptInvitation(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Invitation accepted successfully", null));
    }

    @GetMapping("/api/v1/businesses/{businessId}/members")
    public ResponseEntity<ApiResponse<List<TeamMemberResponse>>> getMembers(
            Authentication authentication,
            @PathVariable UUID businessId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<TeamMemberResponse> members = employeeService.getMembers(businessId, userId);
        return ResponseEntity.ok(ApiResponse.success("Members fetched successfully", members));
    }

    @PatchMapping("/api/v1/businesses/{businessId}/members/{targetUserId}")
    public ResponseEntity<ApiResponse<Void>> updateMember(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable UUID targetUserId,
            @RequestBody UpdateMemberRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        employeeService.updateMember(businessId, targetUserId, userId, request);
        return ResponseEntity.ok(ApiResponse.success("Member updated successfully", null));
    }
}
