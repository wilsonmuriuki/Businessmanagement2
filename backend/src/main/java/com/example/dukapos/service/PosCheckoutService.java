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

    public PosCheckoutService(SaleRepository saleRepository,
                              SaleItemRepository saleItemRepository,
                              ProductRepository productRepository,
                              StockMovementRepository stockMovementRepository,
                              UnitConversionService unitConversionService,
                              MembershipGuard membershipGuard,
                              SubscriptionAccessGuard subscriptionAccessGuard,
                              UserRepository userRepository) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.unitConversionService = unitConversionService;
        this.membershipGuard = membershipGuard;
        this.subscriptionAccessGuard = subscriptionAccessGuard;
        this.userRepository = userRepository;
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
                s.getNotes(),
                s.getSoldAt(),
                itemResponses,
                warnings
        );
    }

    @Transactional
    public SaleResponse completeSale(UUID businessId, UUID userId, CompleteSaleRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyWriteAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        // Idempotency check
        if (request.getClientOperationId() != null) {
            Sale existing = saleRepository.findByClientOperationId(request.getClientOperationId()).orElse(null);
            if (existing != null && existing.getBusinessId().equals(businessId)) {
                return mapToResponse(existing, isOwner, List.of("Idempotent replay: Sale already processed"));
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
        sale.setId(UUID.randomUUID());
        sale.setBusinessId(businessId);
        sale.setRecordedByUserId(userId);
        sale.setPaymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : "CASH");
        sale.setNotes(request.getNotes());
        sale.setClientOperationId(request.getClientOperationId());
        sale.setSoldAt(Instant.now());

        String dateStr = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneId.systemDefault()).format(Instant.now());
        long count = saleRepository.countByBusinessId(businessId) + 1;
        String receiptNumber = String.format("RCP-%s-%04d", dateStr, count);
        sale.setReceiptNumber(receiptNumber);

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
            movement.setReason("POS Sale receipt " + receiptNumber);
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

        // Save Sale with CascadeType.ALL — persists sale and saleItems automatically
        saleRepository.saveAndFlush(sale);
        stockMovementRepository.saveAllAndFlush(stockMovements);
        productRepository.saveAllAndFlush(updatedProducts);

        return mapToResponse(sale, isOwner, warnings);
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
