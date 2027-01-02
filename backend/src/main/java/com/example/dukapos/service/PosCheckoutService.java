package com.example.dukapos.service;

import com.example.dukapos.dto.SalesDtos.*;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import com.example.dukapos.security.MembershipGuard;
import com.example.dukapos.security.SubscriptionAccessGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PosCheckoutService {

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final UnitConversionService unitConversionService;
    private final MembershipGuard membershipGuard;
    private final SubscriptionAccessGuard subscriptionAccessGuard;
    private final UserRepository userRepository;
    private final ReceiptTenderRepository receiptTenderRepository;
    private final MpesaTransactionRepository mpesaTransactionRepository;

    public PosCheckoutService(SaleRepository saleRepository,
                              SaleItemRepository saleItemRepository,
                              ProductRepository productRepository,
                              StockMovementRepository stockMovementRepository,
                              UnitConversionService unitConversionService,
                              MembershipGuard membershipGuard,
                              SubscriptionAccessGuard subscriptionAccessGuard,
                              UserRepository userRepository,
                              ReceiptTenderRepository receiptTenderRepository,
                              MpesaTransactionRepository mpesaTransactionRepository) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.unitConversionService = unitConversionService;
        this.membershipGuard = membershipGuard;
        this.subscriptionAccessGuard = subscriptionAccessGuard;
        this.userRepository = userRepository;
        this.receiptTenderRepository = receiptTenderRepository;
        this.mpesaTransactionRepository = mpesaTransactionRepository;
    }

    private SaleResponse mapToResponse(Sale s, boolean isOwner, List<String> warnings) {
        List<SaleItemResponse> itemResponses = s.getItems() != null ? s.getItems().stream().map(i -> new SaleItemResponse(
                i.getId(),
                i.getProductId(),
                i.getProductNameSnapshot(),
                i.getBaseUnitSnapshot(),
                i.getInputQuantity(),
                i.getInputUnit(),
                i.getBaseQuantity(),
                i.getUnitSellingPrice(),
                isOwner ? i.getUnitPurchaseCost() : null,
                i.getLineDiscount(),
                i.getLineTotal(),
                isOwner ? i.getLineCost() : null,
                isOwner ? i.getLineProfit() : null
        )).collect(Collectors.toList()) : List.of();

        List<TenderResponse> tenderResponses = s.getTenders() != null ? s.getTenders().stream().map(t -> new TenderResponse(
                t.getId(),
                t.getSale() != null ? t.getSale().getId() : s.getId(),
                t.getBusinessId(),
                t.getTenderType(),
                t.getAmount(),
                t.getMpesaReceiptCode(),
                t.getSenderName(),
                t.getMpesaTimestamp(),
                t.getCreatedAt()
        )).collect(Collectors.toList()) : List.of();

        return new SaleResponse(
                s.getId(),
                s.getBusinessId(),
                s.getReceiptNumber(),
                s.getRecordedByUserId(),
                s.getSubtotalAmount(),
                s.getDiscountAmount(),
                s.getTotalAmount(),
                isOwner ? s.getTotalCost() : null,
                isOwner ? s.getGrossProfit() : null,
                s.getPaymentMethod(),
                s.getPaidTotal() != null ? s.getPaidTotal() : s.getTotalAmount(),
                s.getStatus() != null ? s.getStatus() : "COMPLETED",
                s.getNotes(),
                s.getSoldAt(),
                itemResponses,
                tenderResponses,
                warnings
        );
    }

    @Transactional
    protected ReceiptTender processTender(UUID businessId, Sale sale, TenderRequest tReq) {
        if (tReq.getMpesaReceiptCode() != null && !tReq.getMpesaReceiptCode().isBlank()) {
            String code = tReq.getMpesaReceiptCode().trim().toUpperCase();
            if (receiptTenderRepository.existsByBusinessIdAndMpesaReceiptCode(businessId, code)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This M-Pesa code is already on a receipt.");
            }
            // No record yet means a manual code: keep it on the tender only.
            mpesaTransactionRepository.findByMpesaReceiptNumber(code).ifPresent(tx -> {
                if (!businessId.equals(tx.getBusinessId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This payment is not assigned to your shop.");
                }
                if (mpesaTransactionRepository.claimTransactionByCodeAtomically(code, sale.getId(), businessId) == 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "This M-Pesa code is already matched.");
                }
            });
        }
        ReceiptTender tender = new ReceiptTender();
        tender.setId(UUID.randomUUID());
        tender.setSale(sale);
        tender.setBusinessId(businessId);
        tender.setTenderType(tReq.getTenderType() != null ? tReq.getTenderType() : "CASH");
        tender.setAmount(tReq.getAmount() != null ? tReq.getAmount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        tender.setMpesaReceiptCode(tReq.getMpesaReceiptCode() != null ? tReq.getMpesaReceiptCode().trim().toUpperCase() : null);
        tender.setSenderName(tReq.getSenderName());
        tender.setMpesaTimestamp(tReq.getMpesaTimestamp());
        tender.setCreatedAt(Instant.now());
        return tender;
    }

    @Transactional
    public SaleResponse completeSale(UUID businessId, UUID userId, CompleteSaleRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyWriteAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        // Idempotency check
        if (request.getClientOperationId() != null) {
            Sale existing = saleRepository.findByClientOperationId(request.getClientOperationId()).orElse(null);
            if (existing != null) {
                if (existing.getBusinessId().equals(businessId)) {
                    return mapToResponse(existing, isOwner, List.of("Idempotent replay: Sale already processed"));
                } else {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Client operation ID belongs to another business");
                }
            }
        }

        if (request.getId() != null) {
            Sale existing = saleRepository.findById(request.getId()).orElse(null);
            if (existing != null) {
                if (existing.getBusinessId().equals(businessId)) {
                    return mapToResponse(existing, isOwner, List.of("Idempotent replay: Sale already processed"));
                } else {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sale ID belongs to another business");
                }
            }
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart cannot be empty");
        }

        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalCost = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<SaleItem> saleItems = new ArrayList<>();
        List<StockMovement> stockMovements = new ArrayList<>();
        List<Product> updatedProducts = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Sale sale = new Sale();
        sale.setId(request.getId() != null ? request.getId() : UUID.randomUUID());
        sale.setBusinessId(businessId);
        sale.setRecordedByUserId(userId);
        sale.setPaymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : "CASH");
        sale.setNotes(request.getNotes());
        sale.setClientOperationId(request.getClientOperationId());
        sale.setSoldAt(request.getSoldAt() != null ? request.getSoldAt() : Instant.now());

        if (request.getReceiptNumber() != null && !request.getReceiptNumber().isBlank()) {
            sale.setReceiptNumber(request.getReceiptNumber());
        } else {
            String dateStr = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneId.of("Africa/Nairobi")).format(Instant.now());
            long count = saleRepository.countByBusinessId(businessId) + 1;
            String receiptNumber = String.format("RCP-%s-%04d-%s", dateStr, count, UUID.randomUUID().toString().substring(0, 4).toUpperCase());
            sale.setReceiptNumber(receiptNumber);
        }

        for (SaleItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findByIdAndBusinessId(itemReq.getProductId(), businessId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: " + itemReq.getProductId()));

            if (product.isArchived()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot sell archived product: " + product.getName());
            }

            BigDecimal baseQty = unitConversionService.convertToBase(itemReq.getQuantity(), itemReq.getUnit(), product.getBaseUnit());
            BigDecimal lineDiscount = itemReq.getLineDiscount() != null ? itemReq.getLineDiscount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal grossLineTotal = product.getSellingPrice().multiply(baseQty).setScale(2, RoundingMode.HALF_UP);

            if (lineDiscount.compareTo(grossLineTotal) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Line discount cannot exceed gross line total for " + product.getName());
            }

            BigDecimal lineTotal = grossLineTotal.subtract(lineDiscount).setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineTotal).setScale(2, RoundingMode.HALF_UP);

            BigDecimal unitCost = product.getPurchaseCost() != null ? product.getPurchaseCost().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineCost = unitCost.multiply(baseQty).setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineProfit = lineTotal.subtract(lineCost).setScale(2, RoundingMode.HALF_UP);

            totalCost = totalCost.add(lineCost).setScale(2, RoundingMode.HALF_UP);

            SaleItem item = new SaleItem();
            item.setId(UUID.randomUUID());
            item.setSale(sale);
            item.setBusinessId(businessId);
            item.setProductId(product.getId());
            item.setProductNameSnapshot(product.getName());
            item.setBaseUnitSnapshot(product.getBaseUnit());
            item.setInputQuantity(itemReq.getQuantity().setScale(UnitConversionService.STOCK_SCALE, RoundingMode.HALF_UP));
            item.setInputUnit(itemReq.getUnit());
            item.setBaseQuantity(baseQty);
            item.setUnitSellingPrice(product.getSellingPrice().setScale(2, RoundingMode.HALF_UP));
            item.setUnitPurchaseCost(unitCost);
            item.setLineDiscount(lineDiscount);
            item.setLineTotal(lineTotal);
            item.setLineCost(lineCost);
            item.setLineProfit(lineProfit);
            saleItems.add(item);

            BigDecimal previousStock = product.getCurrentStock().setScale(UnitConversionService.STOCK_SCALE, RoundingMode.HALF_UP);
            BigDecimal resultingStock = previousStock.subtract(baseQty).setScale(UnitConversionService.STOCK_SCALE, RoundingMode.HALF_UP);
            product.setCurrentStock(resultingStock);
            product.setUpdatedAt(Instant.now());
            updatedProducts.add(product);

            if (resultingStock.compareTo(BigDecimal.ZERO) < 0) {
                warnings.add("Negative stock warning for " + product.getName() + ": current stock is " + resultingStock);
            }

            StockMovement movement = new StockMovement();
            movement.setId(UUID.randomUUID());
            movement.setBusinessId(businessId);
            movement.setProductId(product.getId());
            movement.setMovementType("SALE");
            movement.setInputQuantity(itemReq.getQuantity().setScale(UnitConversionService.STOCK_SCALE, RoundingMode.HALF_UP));
            movement.setInputUnit(itemReq.getUnit());
            movement.setBaseQuantityDelta(baseQty.negate().setScale(UnitConversionService.STOCK_SCALE, RoundingMode.HALF_UP));
            movement.setPreviousStock(previousStock);
            movement.setResultingStock(resultingStock);
            movement.setUnitCost(unitCost);
            movement.setReferenceType("SALE");
            movement.setReferenceId(sale.getId());
            movement.setReason("POS Sale receipt " + sale.getReceiptNumber());
            movement.setActorUserId(userId);
            movement.setClientOperationId(request.getClientOperationId());
            stockMovements.add(movement);
        }

        BigDecimal discountAmount = request.getDiscountAmount() != null ? request.getDiscountAmount().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (discountAmount.compareTo(subtotal) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart discount cannot exceed subtotal");
        }

        BigDecimal totalAmount = subtotal.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal grossProfit = totalAmount.subtract(totalCost).setScale(2, RoundingMode.HALF_UP);

        sale.setSubtotalAmount(subtotal);
        sale.setDiscountAmount(discountAmount);
        sale.setTotalAmount(totalAmount);
        sale.setTotalCost(totalCost);
        sale.setGrossProfit(grossProfit);
        sale.setItems(saleItems);

        List<ReceiptTender> tenders = new ArrayList<>();
        BigDecimal paidTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (request.getTenders() != null && !request.getTenders().isEmpty()) {
            for (TenderRequest tReq : request.getTenders()) {
                ReceiptTender t = processTender(businessId, sale, tReq);
                tenders.add(t);
                paidTotal = paidTotal.add(t.getAmount());
            }
        } else {
            TenderRequest defaultTender = new TenderRequest();
            defaultTender.setTenderType(request.getPaymentMethod() != null ? request.getPaymentMethod() : "CASH");
            defaultTender.setAmount(totalAmount);
            defaultTender.setMpesaReceiptCode(request.getMpesaReceiptCode());
            defaultTender.setSenderName(request.getSenderName());
            defaultTender.setMpesaTimestamp(request.getMpesaTimestamp());
            ReceiptTender t = processTender(businessId, sale, defaultTender);
            tenders.add(t);
            paidTotal = totalAmount;
        }

        sale.setTenders(tenders);
        sale.setPaidTotal(paidTotal);
        if (paidTotal.compareTo(totalAmount) >= 0) {
            sale.setStatus("COMPLETED");
        } else if (paidTotal.compareTo(BigDecimal.ZERO) > 0) {
            sale.setStatus("PARTIALLY_PAID");
        } else {
            sale.setStatus("OPEN");
        }

        // Save Sale with CascadeType.ALL — persists sale, saleItems, and tenders automatically
        saleRepository.saveAndFlush(sale);
        stockMovementRepository.saveAllAndFlush(stockMovements);
        productRepository.saveAllAndFlush(updatedProducts);

        return mapToResponse(sale, isOwner, warnings);
    }

    @Transactional
    public SaleResponse addTenderToSale(UUID businessId, UUID saleId, UUID userId, TenderRequest tenderReq) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyWriteAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Sale sale = saleRepository.findById(saleId)
                .filter(s -> s.getBusinessId().equals(businessId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));

        if ("COMPLETED".equals(sale.getStatus()) || "PAID".equals(sale.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt is already fully paid");
        }

        ReceiptTender tender = processTender(businessId, sale, tenderReq);
        if (sale.getTenders() == null) {
            sale.setTenders(new ArrayList<>());
        }
        sale.getTenders().add(tender);

        BigDecimal paidTotal = sale.getTenders().stream()
                .map(ReceiptTender::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        sale.setPaidTotal(paidTotal);
        if (paidTotal.compareTo(sale.getTotalAmount()) >= 0) {
            sale.setStatus("COMPLETED");
        } else if (paidTotal.compareTo(BigDecimal.ZERO) > 0) {
            sale.setStatus("PARTIALLY_PAID");
        } else {
            sale.setStatus("OPEN");
        }

        saleRepository.saveAndFlush(sale);
        return mapToResponse(sale, isOwner, List.of());
    }

    public List<MpesaTransaction> getUnmatchedTransactions(UUID businessId, UUID userId, BigDecimal amount, Integer sinceMinutes, Boolean includeAll) {
        membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);

        Instant since = Instant.now().minusSeconds((sinceMinutes != null ? sinceMinutes : 60) * 60L);
        boolean fetchAll = Boolean.TRUE.equals(includeAll);

        if (!fetchAll && amount != null && amount.compareTo(BigDecimal.ZERO) > 0) {
            return mpesaTransactionRepository.findByBusinessIdAndStatusAndAmountAndCreatedAtAfterOrderByMpesaTimestampDesc(
                    businessId, "UNMATCHED", amount.setScale(2, RoundingMode.HALF_UP), since);
        } else {
            return mpesaTransactionRepository.findByBusinessIdAndStatusAndCreatedAtAfterOrderByMpesaTimestampDesc(
                    businessId, "UNMATCHED", since);
        }
    }

    public List<SaleResponse> getSales(UUID businessId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        List<Sale> sales = saleRepository.findAll().stream()
                .filter(s -> s.getBusinessId().equals(businessId))
                .collect(Collectors.toList());

        return sales.stream().map(s -> mapToResponse(s, isOwner, List.of())).collect(Collectors.toList());
    }

    public SaleResponse getSaleById(UUID businessId, UUID saleId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Sale sale = saleRepository.findById(saleId)
                .filter(s -> s.getBusinessId().equals(businessId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));

        return mapToResponse(sale, isOwner, List.of());
    }
}
