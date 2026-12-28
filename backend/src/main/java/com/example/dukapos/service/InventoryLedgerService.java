package com.example.dukapos.service;

import com.example.dukapos.dto.InventoryDtos.*;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.Product;
import com.example.dukapos.model.StockMovement;
import com.example.dukapos.model.User;
import com.example.dukapos.repository.ProductRepository;
import com.example.dukapos.repository.StockMovementRepository;
import com.example.dukapos.repository.UserRepository;
import com.example.dukapos.security.MembershipGuard;
import com.example.dukapos.security.SubscriptionAccessGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class InventoryLedgerService {

    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final UnitConversionService unitConversionService;
    private final MembershipGuard membershipGuard;
    private final SubscriptionAccessGuard subscriptionAccessGuard;
    private final UserRepository userRepository;

    public InventoryLedgerService(ProductRepository productRepository,
                                  StockMovementRepository stockMovementRepository,
                                  UnitConversionService unitConversionService,
                                  MembershipGuard membershipGuard,
                                  SubscriptionAccessGuard subscriptionAccessGuard,
                                  UserRepository userRepository) {
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.unitConversionService = unitConversionService;
        this.membershipGuard = membershipGuard;
        this.subscriptionAccessGuard = subscriptionAccessGuard;
        this.userRepository = userRepository;
    }

    private StockMovementResponse mapToResponse(StockMovement m, String productName, String actorName, boolean isOwner) {
        return new StockMovementResponse(
                m.getId(),
                m.getBusinessId(),
                m.getProductId(),
                productName,
                m.getMovementType(),
                m.getInputQuantity(),
                m.getInputUnit(),
                m.getBaseQuantityDelta(),
                m.getPreviousStock(),
                m.getResultingStock(),
                isOwner ? m.getUnitCost() : null,
                m.getReason(),
                actorName,
                m.getOccurredAt()
        );
    }

    @Transactional
    public StockMovementResponse recordMovement(UUID businessId, UUID userId, CreateMovementRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyWriteAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Product product = productRepository.findByIdAndBusinessId(request.getProductId(), businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        if (request.getClientOperationId() != null) {
            Optional<StockMovement> existing = stockMovementRepository.findByClientOperationId(request.getClientOperationId());
            if (existing.isPresent()) {
                StockMovement m = existing.get();
                User actor = userRepository.findById(userId).orElse(null);
                String actorName = actor != null ? actor.getFullName() : "Unknown";
                return mapToResponse(m, product.getName(), actorName, isOwner);
            }
        }

        BigDecimal baseDelta = unitConversionService.convertToBase(request.getQuantity(), request.getUnit(), product.getBaseUnit());

        String type = request.getMovementType().toUpperCase();
        BigDecimal signedDelta = switch (type) {
            case "STOCK_IN", "ADJUSTMENT_UP" -> baseDelta;
            case "ADJUSTMENT_DOWN", "DAMAGED", "EXPIRED", "MISSING" -> baseDelta.negate();
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid movement type: " + type);
        };

        BigDecimal previousStock = product.getCurrentStock();
        BigDecimal resultingStock = previousStock.add(signedDelta);

        product.setCurrentStock(resultingStock);
        if (type.equals("STOCK_IN") && isOwner && request.getUnitPurchaseCost() != null) {
            product.setPurchaseCost(request.getUnitPurchaseCost());
        }
        product.setUpdatedAt(Instant.now());
        productRepository.save(product);

        StockMovement movement = new StockMovement();
        movement.setBusinessId(businessId);
        movement.setProductId(product.getId());
        movement.setMovementType(type);
        movement.setInputQuantity(request.getQuantity());
        movement.setInputUnit(request.getUnit());
        movement.setBaseQuantityDelta(signedDelta);
        movement.setPreviousStock(previousStock);
        movement.setResultingStock(resultingStock);
        movement.setUnitCost(type.equals("STOCK_IN") ? request.getUnitPurchaseCost() : product.getPurchaseCost());
        movement.setReason(request.getReason());
        movement.setActorUserId(userId);
        movement.setClientOperationId(request.getClientOperationId());
        stockMovementRepository.save(movement);

        User actor = userRepository.findById(userId).orElse(null);
        String actorName = actor != null ? actor.getFullName() : "Unknown";

        return mapToResponse(movement, product.getName(), actorName, isOwner);
    }

    @Transactional
    public StockMovementResponse recordStockCount(UUID businessId, UUID userId, CreateStockCountRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyWriteAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Product product = productRepository.findByIdAndBusinessId(request.getProductId(), businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        BigDecimal countedBase = unitConversionService.convertToBase(request.getCountedQuantity(), request.getUnit(), product.getBaseUnit());
        BigDecimal previousStock = product.getCurrentStock();
        BigDecimal variance = countedBase.subtract(previousStock);

        product.setCurrentStock(countedBase);
        product.setUpdatedAt(Instant.now());
        productRepository.save(product);

        StockMovement movement = new StockMovement();
        movement.setBusinessId(businessId);
        movement.setProductId(product.getId());
        movement.setMovementType("STOCK_COUNT");
        movement.setInputQuantity(request.getCountedQuantity());
        movement.setInputUnit(request.getUnit());
        movement.setBaseQuantityDelta(variance);
        movement.setPreviousStock(previousStock);
        movement.setResultingStock(countedBase);
        movement.setUnitCost(product.getPurchaseCost());
        movement.setReason(request.getReason() != null ? request.getReason() : "Physical stock count variance");
        movement.setActorUserId(userId);
        movement.setClientOperationId(request.getClientOperationId());
        stockMovementRepository.save(movement);

        User actor = userRepository.findById(userId).orElse(null);
        String actorName = actor != null ? actor.getFullName() : "Unknown";

        return mapToResponse(movement, product.getName(), actorName, isOwner);
    }

    public List<StockMovementResponse> getMovements(UUID businessId, UUID userId, UUID productId, String movementType) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        List<StockMovement> movements = stockMovementRepository.findAll();
        return movements.stream()
                .filter(m -> m.getBusinessId().equals(businessId))
                .filter(m -> productId == null || m.getProductId().equals(productId))
                .filter(m -> movementType == null || m.getMovementType().equalsIgnoreCase(movementType))
                .map(m -> {
                    Product p = productRepository.findById(m.getProductId()).orElse(null);
                    String pName = p != null ? p.getName() : "Product";
                    User actor = userRepository.findById(m.getActorUserId()).orElse(null);
                    String actorName = actor != null ? actor.getFullName() : "Unknown";
                    return mapToResponse(m, pName, actorName, isOwner);
                })
                .collect(Collectors.toList());
    }

    public InventorySummaryResponse getInventorySummary(UUID businessId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        List<Product> products = productRepository.findAll().stream()
                .filter(p -> p.getBusinessId().equals(businessId) && !p.isArchived())
                .collect(Collectors.toList());

        long totalSku = products.size();
        long lowStock = products.stream().filter(p -> p.getCurrentStock().compareTo(p.getMinStockThreshold()) <= 0 && p.getCurrentStock().compareTo(BigDecimal.ZERO) > 0).count();
        long negStock = products.stream().filter(p -> p.getCurrentStock().compareTo(BigDecimal.ZERO) < 0).count();

        BigDecimal valuation = BigDecimal.ZERO;
        if (isOwner) {
            for (Product p : products) {
                BigDecimal cost = p.getPurchaseCost() != null ? p.getPurchaseCost() : p.getSellingPrice();
                valuation = valuation.add(p.getCurrentStock().multiply(cost));
            }
        }

        return new InventorySummaryResponse(totalSku, lowStock, negStock, isOwner ? valuation : null);
    }
}
