package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.DashboardDto;
import com.example.dukapos.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/businesses")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/{businessId}/dashboard")
    public ResponseEntity<ApiResponse<DashboardDto>> getDashboard(
            Authentication authentication,
            @PathVariable UUID businessId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        DashboardDto dashboard = dashboardService.getDashboard(businessId, userId);
        return ResponseEntity.ok(ApiResponse.success("Dashboard fetched successfully", dashboard));
    }
}
