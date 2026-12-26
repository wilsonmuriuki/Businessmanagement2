package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.BusinessDtos.*;
import com.example.dukapos.service.BusinessService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/businesses")
public class BusinessController {

    private final BusinessService businessService;

    public BusinessController(BusinessService businessService) {
        this.businessService = businessService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BusinessDetailResponse>> createBusiness(
            Authentication authentication,
            @Valid @RequestBody CreateBusinessRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        BusinessDetailResponse response = businessService.createBusiness(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Business created successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BusinessDetailResponse>>> getUserBusinesses(Authentication authentication) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<BusinessDetailResponse> businesses = businessService.getUserBusinesses(userId);
        return ResponseEntity.ok(ApiResponse.success("Businesses fetched successfully", businesses));
    }

    @GetMapping("/{businessId}")
    public ResponseEntity<ApiResponse<BusinessDetailResponse>> getBusinessDetail(
            Authentication authentication,
            @PathVariable UUID businessId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        BusinessDetailResponse response = businessService.getBusinessDetail(businessId, userId);
        return ResponseEntity.ok(ApiResponse.success("Business detail fetched successfully", response));
    }

    @PatchMapping("/{businessId}")
    public ResponseEntity<ApiResponse<BusinessDetailResponse>> updateBusiness(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestBody UpdateBusinessRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        BusinessDetailResponse response = businessService.updateBusiness(businessId, userId, request);
        return ResponseEntity.ok(ApiResponse.success("Business updated successfully", response));
    }

    @PutMapping("/{businessId}/mpesa-settings")
    public ResponseEntity<ApiResponse<BusinessDetailResponse>> updateMpesaSettings(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody MpesaSettingsRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        BusinessDetailResponse response = businessService.updateMpesaSettings(businessId, userId, request);
        return ResponseEntity.ok(ApiResponse.success("M-Pesa settings updated successfully", response));
    }
}
