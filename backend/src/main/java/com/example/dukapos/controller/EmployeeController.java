package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.EmployeeDtos.*;
import com.example.dukapos.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

    @GetMapping("/api/v1/invitations/accept")
    public ResponseEntity<?> acceptInvitationGet(@RequestParam("token") String token,
                                                   @RequestHeader(value = "Accept", required = false) String acceptHeader) {
        try {
            String html = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"><title>Shop Invitation - Duka POS</title><style>body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background-color: #121212; color: #ffffff; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; padding: 20px; box-sizing: border-box; } .card { background: #1e1e1e; padding: 40px 30px; border-radius: 12px; text-align: center; max-width: 400px; width: 100%; border: 1px solid #333; box-shadow: 0 4px 20px rgba(0,0,0,0.5); } .icon { width: 64px; height: 64px; background: #10b98122; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; color: #10b981; font-size: 32px; margin-bottom: 20px; } h1 { margin: 0 0 10px; font-size: 22px; color: #ffffff; } p { color: #a0a0a0; font-size: 14px; line-height: 1.5; margin-bottom: 25px; }</style></head><body><div class=\"card\"><div class=\"icon\">✉</div><h1>Shop Invitation</h1><p>You have been invited to join a shop team on Duka POS. Open your Duka POS mobile app, go to team invitations, and paste your invitation token to join.</p></div></body></html>";
            return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html);
        } catch (Exception e) {
            String errorHtml = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"><title>Invalid Invitation - Duka POS</title><style>body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background-color: #121212; color: #ffffff; display: flex; align-items: center; justify-content: center; height: 100vh; margin: 0; padding: 20px; box-sizing: border-box; } .card { background: #1e1e1e; padding: 40px 30px; border-radius: 12px; text-align: center; max-width: 400px; width: 100%; border: 1px solid #333; box-shadow: 0 4px 20px rgba(0,0,0,0.5); } .icon { width: 64px; height: 64px; background: #ef444422; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; color: #ef4444; font-size: 32px; margin-bottom: 20px; } h1 { margin: 0 0 10px; font-size: 22px; color: #ffffff; } p { color: #a0a0a0; font-size: 14px; line-height: 1.5; margin-bottom: 25px; }</style></head><body><div class=\"card\"><div class=\"icon\">✕</div><h1>Invalid Invitation</h1><p>This invitation link is invalid or expired.</p></div></body></html>";
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_HTML).body(errorHtml);
        }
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
