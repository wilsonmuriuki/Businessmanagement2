package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.model.Business;
import com.example.dukapos.model.MpesaTransaction;
import com.example.dukapos.repository.BusinessRepository;
import com.example.dukapos.repository.MpesaTransactionRepository;
import com.example.dukapos.service.MpesaC2bService;
import com.example.dukapos.service.PosCheckoutService;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
public class MpesaC2bController {

    private static final Logger log = LoggerFactory.getLogger(MpesaC2bController.class);

    private final MpesaTransactionRepository mpesaTransactionRepository;
    private final BusinessRepository businessRepository;
    private final PosCheckoutService posCheckoutService;
    private final MpesaC2bService mpesaC2bService;

    @Value("${c2b.webhook-secret:}")
    private String webhookSecret;

    @Value("${c2b.admin-key:}")
    private String adminKey;

    public MpesaC2bController(MpesaTransactionRepository mpesaTransactionRepository,
                              BusinessRepository businessRepository,
                              PosCheckoutService posCheckoutService,
                              MpesaC2bService mpesaC2bService) {
        this.mpesaTransactionRepository = mpesaTransactionRepository;
        this.businessRepository = businessRepository;
        this.posCheckoutService = posCheckoutService;
        this.mpesaC2bService = mpesaC2bService;
    }

    private void validateSecret(String secretToken) {
        if (webhookSecret == null || webhookSecret.isBlank() || !webhookSecret.trim().equals(secretToken)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        }
    }

    private void validateAdminKey(HttpServletRequest request) {
        String reqKey = request.getHeader("X-Admin-Key");
        if (adminKey == null || adminKey.isBlank() || !adminKey.trim().equals(reqKey)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid admin key");
        }
    }

    @PostMapping("/api/v1/payments/c2b/{secretToken}/validation")
    public ResponseEntity<Map<String, Object>> c2bValidation(
            @PathVariable String secretToken,
            @RequestBody Map<String, Object> payload
    ) {
        validateSecret(secretToken);
        log.info("Received C2B validation webhook. Payload keys: {}, BusinessShortCode: {}, TransID: {}",
                payload != null ? payload.keySet() : "null",
                payload != null ? payload.get("BusinessShortCode") : "null",
                payload != null ? payload.get("TransID") : "null");
        Map<String, Object> response = new HashMap<>();
        response.put("ResultCode", 0);
        response.put("ResultDesc", "Accepted");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/v1/payments/c2b/{secretToken}/confirmation")
    public ResponseEntity<Map<String, Object>> c2bConfirmation(
            @PathVariable String secretToken,
            @RequestBody Map<String, Object> payload
    ) {
        validateSecret(secretToken);
        log.info("Received C2B confirmation webhook. Payload keys: {}, BusinessShortCode: {}, TransID: {}, TransAmount: {}",
                payload != null ? payload.keySet() : "null",
                payload != null ? payload.get("BusinessShortCode") : "null",
                payload != null ? payload.get("TransID") : "null",
                payload != null ? payload.get("TransAmount") : "null");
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

        // Idempotency check: duplicate TransID must acknowledge cleanly without creating a second record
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
                mpesaTime = ldt.atZone(ZoneId.of("Africa/Nairobi")).toInstant();
            } catch (Exception ignored) {}
        }

        UUID businessId = null;
        if (shortCode != null) {
            Optional<Business> bOpt = businessRepository.findAll().stream()
                    .filter(b -> "ACTIVE".equalsIgnoreCase(b.getMpesaC2bStatus()) &&
                            (shortCode.equals(b.getMpesaStoreNumber()) ||
                             shortCode.equals(b.getMpesaTillNumber()) ||
                             shortCode.equals(b.getTillNumber())))
                    .findFirst();
            if (bOpt.isPresent()) {
                businessId = bOpt.get().getId();
            } else {
                log.warn("Received C2B confirmation for unknown or inactive store shortcode: {}", shortCode);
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

        try {
            mpesaTransactionRepository.save(tx);
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to save C2B confirmation transaction: {}", transId, e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save transaction");
        }

        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/v1/internal/c2b/register/{businessId}")
    public ResponseEntity<ApiResponse<Void>> registerC2bUrl(
            HttpServletRequest request,
            @PathVariable UUID businessId
    ) {
        validateAdminKey(request);
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Business not found"));

        if (business.getMpesaStoreNumber() == null || business.getMpesaStoreNumber().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Business does not have a configured store number");
        }

        boolean success = mpesaC2bService.registerC2bUrlForBusiness(business);
        if (success) {
            return ResponseEntity.ok(ApiResponse.success("C2B URL registered successfully and shop set to ACTIVE", null));
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to register C2B URL with Daraja");
        }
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
