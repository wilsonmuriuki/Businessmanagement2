package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.model.Business;
import com.example.dukapos.model.MpesaTransaction;
import com.example.dukapos.repository.BusinessRepository;
import com.example.dukapos.repository.MpesaTransactionRepository;
import com.example.dukapos.service.PosCheckoutService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
public class MpesaC2bController {

    private final MpesaTransactionRepository mpesaTransactionRepository;
    private final BusinessRepository businessRepository;
    private final PosCheckoutService posCheckoutService;

    public MpesaC2bController(MpesaTransactionRepository mpesaTransactionRepository,
                              BusinessRepository businessRepository,
                              PosCheckoutService posCheckoutService) {
        this.mpesaTransactionRepository = mpesaTransactionRepository;
        this.businessRepository = businessRepository;
        this.posCheckoutService = posCheckoutService;
    }

    @PostMapping("/api/v1/mpesa/c2b/validation")
    public ResponseEntity<Map<String, Object>> c2bValidation(@RequestBody Map<String, Object> payload) {
        Map<String, Object> response = new HashMap<>();
        response.put("ResultCode", 0);
        response.put("ResultDesc", "Accepted");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/v1/mpesa/c2b/confirmation")
    public ResponseEntity<Map<String, Object>> c2bConfirmation(@RequestBody Map<String, Object> payload) {
        Map<String, Object> response = new HashMap<>();
        response.put("ResultCode", 0);
        response.put("ResultDesc", "Accepted");

        if (payload == null || !payload.containsKey("TransID")) {
            return ResponseEntity.ok(response);
        }

        String transId = (String) payload.get("TransID");
        if (transId == null || transId.isBlank()) {
            return ResponseEntity.ok(response);
        }

        // Idempotency check
        Optional<MpesaTransaction> existing = mpesaTransactionRepository.findByMpesaReceiptNumber(transId);
        if (existing.isPresent()) {
            return ResponseEntity.ok(response);
        }

        String transAmountStr = payload.get("TransAmount") != null ? payload.get("TransAmount").toString() : "0";
        BigDecimal amount = new BigDecimal(transAmountStr);

        String shortCode = payload.get("BusinessShortCode") != null ? payload.get("BusinessShortCode").toString() : null;
        String msisdn = payload.get("MSISDN") != null ? payload.get("MSISDN").toString() : "";
        String maskedMsisdn = msisdn.length() >= 9
                ? msisdn.substring(0, 4) + "****" + msisdn.substring(msisdn.length() - 3)
                : msisdn;

        String firstName = payload.get("FirstName") != null ? payload.get("FirstName").toString() : "";
        String lastName = payload.get("LastName") != null ? payload.get("LastName").toString() : "";
        String kycName = payload.get("KYCName") != null ? payload.get("KYCName").toString() : "";
        String senderName = !kycName.isBlank() ? kycName : (firstName + " " + lastName).trim();
        if (senderName.isBlank()) senderName = "M-Pesa Customer";

        String transTimeStr = payload.get("TransTime") != null ? payload.get("TransTime").toString() : "";
        Instant mpesaTime = Instant.now();
        if (transTimeStr.length() == 14) {
            try {
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
                LocalDateTime ldt = LocalDateTime.parse(transTimeStr, fmt);
                mpesaTime = ldt.atZone(ZoneId.systemDefault()).toInstant();
            } catch (Exception ignored) {}
        }

        // Lookup business by till number / shortcode
        UUID businessId = null;
        if (shortCode != null) {
            Optional<Business> bOpt = businessRepository.findAll().stream()
                    .filter(b -> shortCode.equals(b.getTillNumber()))
                    .findFirst();
            if (bOpt.isPresent()) {
                businessId = bOpt.get().getId();
            }
        }

        MpesaTransaction tx = new MpesaTransaction();
        tx.setMpesaReceiptNumber(transId);
        tx.setAmount(amount);
        tx.setSenderName(senderName);
        tx.setMsisdnMasked(maskedMsisdn);
        tx.setMpesaTimestamp(mpesaTime);
        tx.setStatus("UNMATCHED");
        tx.setTillNumber(shortCode);
        tx.setBusinessId(businessId);
        tx.setCreatedAt(Instant.now());

        mpesaTransactionRepository.save(tx);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/v1/mpesa/transactions/unmatched")
    public ResponseEntity<ApiResponse<List<MpesaTransaction>>> getUnmatchedTransactionsGlobal(
            Authentication authentication,
            @RequestParam UUID businessId,
            @RequestParam(required = false) BigDecimal amount,
            @RequestParam(required = false, defaultValue = "60") Integer sinceMinutes,
            @RequestParam(required = false, defaultValue = "false") Boolean includeAll
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<MpesaTransaction> txs = posCheckoutService.getUnmatchedTransactions(businessId, userId, amount, sinceMinutes, includeAll);
        return ResponseEntity.ok(ApiResponse.success("Unmatched transactions fetched successfully", txs));
    }

    @GetMapping("/api/v1/businesses/{businessId}/mpesa/transactions/unmatched")
    public ResponseEntity<ApiResponse<List<MpesaTransaction>>> getUnmatchedTransactionsByBusiness(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestParam(required = false) BigDecimal amount,
            @RequestParam(required = false, defaultValue = "60") Integer sinceMinutes,
            @RequestParam(required = false, defaultValue = "false") Boolean includeAll
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<MpesaTransaction> txs = posCheckoutService.getUnmatchedTransactions(businessId, userId, amount, sinceMinutes, includeAll);
        return ResponseEntity.ok(ApiResponse.success("Unmatched transactions fetched successfully", txs));
    }
}
