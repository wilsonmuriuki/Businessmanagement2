package com.example.dukapos.service;

import com.example.dukapos.dto.InventoryDtos.CreateMovementRequest;
import com.example.dukapos.dto.InventoryDtos.StockMovementResponse;
import com.example.dukapos.dto.ProductDtos.CreateProductRequest;
import com.example.dukapos.dto.ProductDtos.ProductResponse;
import com.example.dukapos.dto.SalesDtos;
import com.example.dukapos.dto.SalesDtos.CompleteSaleRequest;
import com.example.dukapos.dto.SalesDtos.SaleResponse;
import com.example.dukapos.dto.SyncDtos.*;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.Product;
import com.example.dukapos.model.Sale;
import com.example.dukapos.model.StockMovement;
import com.example.dukapos.model.SyncOperationLog;
import com.example.dukapos.repository.*;
import com.example.dukapos.security.MembershipGuard;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SyncService {

    private final SyncOperationLogRepository syncLogRepository;
    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final StockMovementRepository stockMovementRepository;
    private final MembershipGuard membershipGuard;
    private final PosCheckoutService posCheckoutService;
    private final InventoryLedgerService inventoryLedgerService;
    private final ProductService productService;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public SyncService(SyncOperationLogRepository syncLogRepository,
                       ProductRepository productRepository,
                       SaleRepository saleRepository,
                       StockMovementRepository stockMovementRepository,
                       MembershipGuard membershipGuard,
                       PosCheckoutService posCheckoutService,
                       InventoryLedgerService inventoryLedgerService,
                       ProductService productService,
                       TransactionTemplate transactionTemplate) {
        this.syncLogRepository = syncLogRepository;
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.membershipGuard = membershipGuard;
        this.posCheckoutService = posCheckoutService;
        this.inventoryLedgerService = inventoryLedgerService;
        this.productService = productService;
        this.transactionTemplate = transactionTemplate;
    }

    private boolean isPermanentConflict(Throwable cause) {
        if (cause instanceof ResponseStatusException) {
            int code = ((ResponseStatusException) cause).getStatusCode().value();
            return code == 400 || code == 404 || code == 409;
        }
        return cause instanceof IllegalArgumentException;
    }

    public List<SyncOperationResult> pushSync(UUID businessId, UUID userId, SyncPushRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        List<SyncOperationResult> results = new ArrayList<>();

        if (request.getOperations() == null) return results;

        for (SyncOperationItem op : request.getOperations()) {
            results.add(processSingleOperation(businessId, userId, op));
        }

        return results;
    }

    public SyncOperationResult processSingleOperation(UUID businessId, UUID userId, SyncOperationItem op) {
        UUID opId = op.getOperationId();

        Optional<Sale> existingSaleOpt = saleRepository.findByClientOperationId(opId);
        if (existingSaleOpt.isPresent()) {
            Sale existingSale = existingSaleOpt.get();
            if (existingSale.getBusinessId().equals(businessId)) {
                SyncOperationLog log = syncLogRepository.findByClientOperationId(opId).orElseGet(() -> {
                    SyncOperationLog newLog = new SyncOperationLog();
                    newLog.setBusinessId(businessId);
                    newLog.setClientOperationId(opId);
                    newLog.setOperationType(op.getOperationType());
                    newLog.setActorUserId(userId);
                    return newLog;
                });
                log.setStatus("APPLIED");
                log.setResultRefId(existingSale.getId());
                log.setDetailMessage(null);
                syncLogRepository.save(log);

                return new SyncOperationResult(opId, "DUPLICATE_REPLAY", "Operation already applied (sale found)", existingSale.getId(), Collections.emptyList());
            }
        }

        Optional<SyncOperationLog> existingLog = syncLogRepository.findByClientOperationId(opId);
        if (existingLog.isPresent()) {
            SyncOperationLog log = existingLog.get();
            if ("APPLIED".equalsIgnoreCase(log.getStatus())) {
                return new SyncOperationResult(opId, "DUPLICATE_REPLAY", "Operation already processed idempotently", log.getResultRefId(), Collections.emptyList());
            } else if ("CONFLICT".equalsIgnoreCase(log.getStatus())) {
                if (log.getDetailMessage() != null && log.getDetailMessage().contains("Unknown operation type: CREATE_PRODUCT")) {
                    // Allow reprocessing for CREATE_PRODUCT conflict caused by unknown operation type
                } else {
                    return new SyncOperationResult(opId, "CONFLICT", log.getDetailMessage() != null ? log.getDetailMessage() : "Operation previously conflicted", log.getResultRefId(), Collections.emptyList());
                }
            }
        }

        try {
            return transactionTemplate.execute(status -> {
                UUID resultRefId = null;
                List<String> warnings = Collections.emptyList();

                if ("CREATE_SALE".equalsIgnoreCase(op.getOperationType())) {
                    CompleteSaleRequest saleReq = objectMapper.convertValue(op.getPayload(), CompleteSaleRequest.class);
                    saleReq.setClientOperationId(opId);
                    SaleResponse saleRes = posCheckoutService.completeSale(businessId, userId, saleReq);
                    resultRefId = saleRes.getId();
                    warnings = saleRes.getLowOrNegativeStockWarnings();
                } else if ("RECORD_STOCK_MOVEMENT".equalsIgnoreCase(op.getOperationType())) {
                    CreateMovementRequest movReq = objectMapper.convertValue(op.getPayload(), CreateMovementRequest.class);
                    movReq.setClientOperationId(opId);
                    StockMovementResponse movRes = inventoryLedgerService.recordMovement(businessId, userId, movReq);
                    resultRefId = movRes.getId();
                } else if ("CREATE_PRODUCT".equalsIgnoreCase(op.getOperationType())) {
                    CreateProductRequest prodReq = objectMapper.convertValue(op.getPayload(), CreateProductRequest.class);
                    prodReq.setClientOperationId(opId);
                    ProductResponse prodRes = productService.createProduct(businessId, userId, prodReq);
                    resultRefId = prodRes.getId();
                } else {
                    throw new IllegalArgumentException("Unknown operation type: " + op.getOperationType());
                }

                SyncOperationLog log = syncLogRepository.findByClientOperationId(opId).orElseGet(() -> {
                    SyncOperationLog newLog = new SyncOperationLog();
                    newLog.setBusinessId(businessId);
                    newLog.setClientOperationId(opId);
                    newLog.setOperationType(op.getOperationType());
                    newLog.setActorUserId(userId);
                    return newLog;
                });
                log.setStatus("APPLIED");
                log.setResultRefId(resultRefId);
                log.setDetailMessage(null);
                syncLogRepository.save(log);

                return new SyncOperationResult(opId, "APPLIED", "Successfully applied", resultRefId, warnings);
            });
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;

            if (isPermanentConflict(cause)) {
                transactionTemplate.execute(status -> {
                    SyncOperationLog log = syncLogRepository.findByClientOperationId(opId).orElse(null);
                    if (log != null && "APPLIED".equalsIgnoreCase(log.getStatus())) {
                        return null; // Never overwrite an APPLIED log with CONFLICT!
                    }
                    if (log == null) {
                        log = new SyncOperationLog();
                        log.setBusinessId(businessId);
                        log.setClientOperationId(opId);
                        log.setOperationType(op.getOperationType());
                        log.setActorUserId(userId);
                    }
                    log.setStatus("CONFLICT");
                    log.setDetailMessage(cause.getMessage());
                    syncLogRepository.save(log);
                    return null;
                });
                return new SyncOperationResult(opId, "CONFLICT", cause.getMessage(), null, Collections.emptyList());
            } else {
                // Temporary error (402, 403, 5xx, IllegalStateException, database lock error) -> NO log saved, item stays queued for retry
                return new SyncOperationResult(opId, "RETRY_TEMPORARY_ERROR", "Temporary server/paywall error: " + cause.getMessage(), null, Collections.emptyList());
            }
        }
    }

    @Transactional(readOnly = true)
    public SyncPullResponse pullSync(UUID businessId, UUID userId, Instant since, int limit) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        boolean isOwner = "OWNER".equals(membership.getRole());
        Instant cursor = since != null ? since : Instant.EPOCH;

        List<Product> products = productRepository.findByBusinessIdAndUpdatedAtAfter(businessId, cursor);
        if (products.size() > limit) {
            products = products.subList(0, limit);
        }

        List<ProductResponse> prodResponses = products.stream().map(p -> new ProductResponse(
                p.getId(), p.getBusinessId(), p.getName(), p.getCategory(), p.getBarcode(), p.getBaseUnit(),
                p.getSellingPrice(), isOwner ? p.getPurchaseCost() : null, p.getCurrentStock(), p.getMinStockThreshold(),
                p.isArchived(), p.getCreatedAt(), p.getUpdatedAt()
        )).collect(Collectors.toList());

        List<Sale> sales = saleRepository.findByBusinessIdAndSoldAtAfter(businessId, cursor);
        if (sales.size() > limit) {
            sales = sales.subList(0, limit);
        }

        List<SaleResponse> saleResponses = sales.stream().map(s -> {
            List<SalesDtos.SaleItemResponse> itemRes = s.getItems().stream().map(i -> new SalesDtos.SaleItemResponse(
                    i.getId(), i.getProductId(), i.getProductNameSnapshot(), i.getBaseUnitSnapshot(), i.getInputQuantity(), i.getInputUnit(),
                    i.getBaseQuantity(), i.getUnitSellingPrice(), isOwner ? i.getUnitPurchaseCost() : null, i.getLineDiscount(), i.getLineTotal(),
                    isOwner ? i.getLineCost() : null, isOwner ? i.getLineProfit() : null
            )).collect(Collectors.toList());

            List<SalesDtos.TenderResponse> tenderRes = s.getTenders() != null ? s.getTenders().stream().map(t -> new SalesDtos.TenderResponse(
                    t.getId(), t.getSale() != null ? t.getSale().getId() : s.getId(), t.getBusinessId(), t.getTenderType(), t.getAmount(), t.getMpesaReceiptCode(), t.getSenderName(), t.getMpesaTimestamp(), t.getCreatedAt()
            )).collect(Collectors.toList()) : Collections.emptyList();

            return new SaleResponse(
                    s.getId(), s.getBusinessId(), s.getReceiptNumber(), s.getRecordedByUserId(), s.getSubtotalAmount(), s.getDiscountAmount(),
                    s.getTotalAmount(), isOwner ? s.getTotalCost() : null, isOwner ? s.getGrossProfit() : null, s.getPaymentMethod(),
                    s.getPaidTotal() != null ? s.getPaidTotal() : s.getTotalAmount(), s.getStatus() != null ? s.getStatus() : "PAID",
                    s.getNotes(), s.getSoldAt(), itemRes, tenderRes, Collections.emptyList()
            );
        }).collect(Collectors.toList());

        List<StockMovement> movements = stockMovementRepository.findByBusinessIdAndCreatedAtAfter(businessId, cursor);
        if (movements.size() > limit) {
            movements = movements.subList(0, limit);
        }

        List<StockMovementResponse> movResponses = movements.stream().map(m -> {
            Product p = productRepository.findById(m.getProductId()).orElse(null);
            String pName = p != null ? p.getName() : "Product";
            return new StockMovementResponse(
                    m.getId(), m.getBusinessId(), m.getProductId(), pName, m.getMovementType(), m.getInputQuantity(), m.getInputUnit(),
                    m.getBaseQuantityDelta(), m.getPreviousStock(), m.getResultingStock(), isOwner ? m.getUnitCost() : null, m.getReason(), "System", m.getOccurredAt()
            );
        }).collect(Collectors.toList());

        return new SyncPullResponse(prodResponses, saleResponses, movResponses, Instant.now());
    }
}
