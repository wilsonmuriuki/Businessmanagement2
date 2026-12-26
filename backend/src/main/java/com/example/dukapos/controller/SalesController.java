package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.SalesDtos.*;
import com.example.dukapos.service.PosCheckoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/sales")
public class SalesController {

    private final PosCheckoutService posCheckoutService;

    public SalesController(PosCheckoutService posCheckoutService) {
        this.posCheckoutService = posCheckoutService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SaleResponse>> completeSale(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody CompleteSaleRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        SaleResponse response = posCheckoutService.completeSale(businessId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Sale completed successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SaleResponse>>> getSales(
            Authentication authentication,
            @PathVariable UUID businessId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<SaleResponse> sales = posCheckoutService.getSales(businessId, userId);
        return ResponseEntity.ok(ApiResponse.success("Sales fetched successfully", sales));
    }

    @GetMapping("/{saleId}")
    public ResponseEntity<ApiResponse<SaleResponse>> getSaleById(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable UUID saleId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        SaleResponse response = posCheckoutService.getSaleById(businessId, saleId, userId);
        return ResponseEntity.ok(ApiResponse.success("Sale fetched successfully", response));
    }

    @PostMapping("/{saleId}/tenders")
    public ResponseEntity<ApiResponse<SaleResponse>> addTenderToSale(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable UUID saleId,
            @Valid @RequestBody TenderRequest tenderRequest
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        SaleResponse response = posCheckoutService.addTenderToSale(businessId, saleId, userId, tenderRequest);
        return ResponseEntity.ok(ApiResponse.success("Tender added successfully", response));
    }
}
