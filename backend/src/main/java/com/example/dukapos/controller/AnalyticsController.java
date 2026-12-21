package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.AnalyticsDtos.*;
import com.example.dukapos.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/sales")
    public ResponseEntity<ApiResponse<SalesAnalyticsResponse>> getSalesAnalytics(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestParam(defaultValue = "DAILY") String granularity,
            @RequestParam(defaultValue = "30") int days
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        SalesAnalyticsResponse response = analyticsService.getSalesAnalytics(businessId, userId, granularity, days);
        return ResponseEntity.ok(ApiResponse.success("Sales analytics fetched successfully", response));
    }

    @GetMapping("/products")
    public ResponseEntity<ApiResponse<ProductAnalyticsResponse>> getProductAnalytics(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "10") int limit
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        ProductAnalyticsResponse response = analyticsService.getProductAnalytics(businessId, userId, days, limit);
        return ResponseEntity.ok(ApiResponse.success("Product analytics fetched successfully", response));
    }

    @GetMapping("/inventory-recommendations")
    public ResponseEntity<ApiResponse<InventoryRecommendationsResponse>> getInventoryRecommendations(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestParam(defaultValue = "14") int lookbackDays,
            @RequestParam(defaultValue = "7") int coverDays
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        InventoryRecommendationsResponse response = analyticsService.getInventoryRecommendations(businessId, userId, lookbackDays, coverDays);
        return ResponseEntity.ok(ApiResponse.success("Inventory recommendations fetched successfully", response));
    }
}
