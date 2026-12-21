package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.SyncDtos.*;
import com.example.dukapos.service.SyncService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/sync")
public class SyncController {

    private final SyncService syncService;

    public SyncController(SyncService syncService) {
        this.syncService = syncService;
    }

    @PostMapping("/push")
    public ResponseEntity<ApiResponse<List<SyncOperationResult>>> pushSync(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody SyncPushRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<SyncOperationResult> results = syncService.pushSync(businessId, userId, request);
        return ResponseEntity.ok(ApiResponse.success("Sync push processed successfully", results));
    }

    @GetMapping("/pull")
    public ResponseEntity<ApiResponse<SyncPullResponse>> pullSync(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestParam(required = false) Instant since,
            @RequestParam(defaultValue = "100") int limit
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        SyncPullResponse response = syncService.pullSync(businessId, userId, since, limit);
        return ResponseEntity.ok(ApiResponse.success("Sync pull fetched successfully", response));
    }
}
