package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.InventoryDtos.*;
import com.example.dukapos.service.InventoryLedgerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/inventory")
public class InventoryController {

    private final InventoryLedgerService inventoryLedgerService;

    public InventoryController(InventoryLedgerService inventoryLedgerService) {
        this.inventoryLedgerService = inventoryLedgerService;
    }

    @PostMapping("/movements")
    public ResponseEntity<ApiResponse<StockMovementResponse>> recordMovement(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody CreateMovementRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        StockMovementResponse response = inventoryLedgerService.recordMovement(businessId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Stock movement recorded successfully", response));
    }

    @PostMapping("/stock-counts")
    public ResponseEntity<ApiResponse<StockMovementResponse>> recordStockCount(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody CreateStockCountRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        StockMovementResponse response = inventoryLedgerService.recordStockCount(businessId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Physical stock count recorded successfully", response));
    }

    @GetMapping("/movements")
    public ResponseEntity<ApiResponse<List<StockMovementResponse>>> getMovements(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) String movementType
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<StockMovementResponse> movements = inventoryLedgerService.getMovements(businessId, userId, productId, movementType);
        return ResponseEntity.ok(ApiResponse.success("Movements fetched successfully", movements));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<InventorySummaryResponse>> getInventorySummary(
            Authentication authentication,
            @PathVariable UUID businessId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        InventorySummaryResponse summary = inventoryLedgerService.getInventorySummary(businessId, userId);
        return ResponseEntity.ok(ApiResponse.success("Inventory summary fetched successfully", summary));
    }
}
