package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.SalesDtos.SaleResponse;
import com.example.dukapos.dto.SalesDtos.TenderRequest;
import com.example.dukapos.model.Sale;
import com.example.dukapos.repository.SaleRepository;
import com.example.dukapos.service.PosCheckoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/receipts")
public class ReceiptsController {

    private final PosCheckoutService posCheckoutService;
    private final SaleRepository saleRepository;

    public ReceiptsController(PosCheckoutService posCheckoutService, SaleRepository saleRepository) {
        this.posCheckoutService = posCheckoutService;
        this.saleRepository = saleRepository;
    }

    @PostMapping("/{receiptId}/tenders")
    public ResponseEntity<ApiResponse<SaleResponse>> addTender(
            Authentication authentication,
            @PathVariable UUID receiptId,
            @Valid @RequestBody TenderRequest tenderRequest
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        Sale sale = saleRepository.findById(receiptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found"));
        SaleResponse response = posCheckoutService.addTenderToSale(sale.getBusinessId(), receiptId, userId, tenderRequest);
        return ResponseEntity.ok(ApiResponse.success("Tender added to receipt successfully", response));
    }
}
