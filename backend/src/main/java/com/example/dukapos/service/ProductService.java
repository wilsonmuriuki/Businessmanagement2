package com.example.dukapos.service;

import com.example.dukapos.dto.ProductDtos.*;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.Product;
import com.example.dukapos.model.StockMovement;
import com.example.dukapos.repository.ProductRepository;
import com.example.dukapos.repository.StockMovementRepository;
import com.example.dukapos.security.MembershipGuard;
import com.example.dukapos.security.SubscriptionAccessGuard;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final UnitConversionService unitConversionService;
    private final MembershipGuard membershipGuard;
    private final SubscriptionAccessGuard subscriptionAccessGuard;

    public ProductService(ProductRepository productRepository,
                          StockMovementRepository stockMovementRepository,
                          UnitConversionService unitConversionService,
                          MembershipGuard membershipGuard,
                          SubscriptionAccessGuard subscriptionAccessGuard) {
        this.productRepository = productRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.unitConversionService = unitConversionService;
        this.membershipGuard = membershipGuard;
        this.subscriptionAccessGuard = subscriptionAccessGuard;
    }

    private ProductResponse mapToResponse(Product p, boolean isOwner) {
        return new ProductResponse(
                p.getId(),
                p.getBusinessId(),
                p.getName(),
                p.getCategory(),
                p.getBarcode(),
                p.getBaseUnit(),
                p.getSellingPrice(),
                isOwner ? p.getPurchaseCost() : null,
                p.getCurrentStock(),
                p.getMinStockThreshold(),
                p.isArchived(),
                p.getCreatedAt(),
                p.getUpdatedAt()
        );
    }

    @Transactional
    public ProductResponse createProduct(UUID businessId, UUID userId, CreateProductRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, "OWNER");
        subscriptionAccessGuard.verifyWriteAccess(businessId);

        if (request.getId() != null) {
            Optional<Product> existingOpt = productRepository.findById(request.getId());
            if (existingOpt.isPresent()) {
                Product existing = existingOpt.get();
                if (existing.getBusinessId().equals(businessId)) {
                    return mapToResponse(existing, true);
                } else {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Product ID belongs to another business");
                }
            }
        }

        if (request.getBarcode() != null && !request.getBarcode().isBlank()) {
            if (productRepository.existsByBarcodeAndBusinessIdAndIsArchivedFalse(request.getBarcode().trim(), businessId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Barcode already exists for an active product in this business");
            }
        }

        BigDecimal stockDelta = request.getInitialStock() != null ? request.getInitialStock() : BigDecimal.ZERO;

        Product product = new Product();
        if (request.getId() != null) {
            product.setId(request.getId());
        }
        product.setBusinessId(businessId);
        product.setName(request.getName());
        product.setCategory(request.getCategory());
        product.setBarcode(request.getBarcode() != null ? request.getBarcode().trim() : null);
        product.setBaseUnit(request.getBaseUnit() != null ? request.getBaseUnit() : "UNIT");
        product.setSellingPrice(request.getSellingPrice());
        product.setPurchaseCost(request.getPurchaseCost());
        product.setCurrentStock(stockDelta);
        product.setMinStockThreshold(request.getMinStockThreshold() != null ? request.getMinStockThreshold() : BigDecimal.ZERO);
        Product savedProduct = productRepository.save(product);

        if (stockDelta.compareTo(BigDecimal.ZERO) > 0) {
            StockMovement movement = new StockMovement();
            movement.setBusinessId(businessId);
            movement.setProductId(savedProduct.getId());
            movement.setMovementType("INITIAL_STOCK");
            movement.setInputQuantity(stockDelta);
            movement.setInputUnit(savedProduct.getBaseUnit());
            movement.setBaseQuantityDelta(stockDelta);
            movement.setPreviousStock(BigDecimal.ZERO);
            movement.setResultingStock(stockDelta);
            movement.setUnitCost(savedProduct.getPurchaseCost());
            movement.setReason("Initial stock upon product creation");
            movement.setActorUserId(userId);
            stockMovementRepository.save(movement);
        }

        return mapToResponse(savedProduct, true);
    }

    public List<ProductResponse> getProducts(UUID businessId, UUID userId, String search, String category, Boolean lowStockOnly, Boolean includeArchived) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("businessId"), businessId));

            if (includeArchived == null || !includeArchived) {
                predicates.add(cb.isFalse(root.get("isArchived")));
            }
            if (category != null && !category.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("category")), category.toLowerCase().trim()));
            }
            if (search != null && !search.isBlank()) {
                String like = "%" + search.toLowerCase().trim() + "%";
                Predicate nameMatch = cb.like(cb.lower(root.get("name")), like);
                Predicate barcodeMatch = cb.like(cb.lower(root.get("barcode")), like);
                predicates.add(cb.or(nameMatch, barcodeMatch));
            }
            if (lowStockOnly != null && lowStockOnly) {
                predicates.add(cb.lessThanOrEqualTo(root.get("currentStock"), root.get("minStockThreshold")));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        List<Product> products = productRepository.findAll(spec);
        return products.stream().map(p -> mapToResponse(p, isOwner)).collect(Collectors.toList());
    }

    public ProductResponse getProductById(UUID businessId, UUID productId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Product product = productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        return mapToResponse(product, isOwner);
    }

    public ProductResponse getProductByBarcode(UUID businessId, String barcode, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Product product = productRepository.findByBarcodeAndBusinessIdAndIsArchivedFalse(barcode.trim(), businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        return mapToResponse(product, isOwner);
    }

    @Transactional
    public ProductResponse updateProduct(UUID businessId, UUID productId, UUID userId, UpdateProductRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, "OWNER");
        subscriptionAccessGuard.verifyWriteAccess(businessId);

        Product product = productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        if (request.getBarcode() != null) {
            String newBarcode = request.getBarcode().trim();
            if (!newBarcode.equals(product.getBarcode())) {
                if (productRepository.existsByBarcodeAndBusinessIdAndIsArchivedFalse(newBarcode, businessId)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Barcode already exists for an active product");
                }
                product.setBarcode(newBarcode.isBlank() ? null : newBarcode);
            }
        }

        if (request.getName() != null) product.setName(request.getName());
        if (request.getCategory() != null) product.setCategory(request.getCategory());
        if (request.getBaseUnit() != null) product.setBaseUnit(request.getBaseUnit());
        if (request.getSellingPrice() != null) product.setSellingPrice(request.getSellingPrice());
        if (request.getPurchaseCost() != null) product.setPurchaseCost(request.getPurchaseCost());
        if (request.getMinStockThreshold() != null) product.setMinStockThreshold(request.getMinStockThreshold());
        product.setUpdatedAt(Instant.now());

        productRepository.save(product);
        return mapToResponse(product, true);
    }

    @Transactional
    public void archiveProduct(UUID businessId, UUID productId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, "OWNER");
        subscriptionAccessGuard.verifyWriteAccess(businessId);

        Product product = productRepository.findByIdAndBusinessId(productId, businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        product.setArchived(true);
        product.setBarcode(null);
        product.setUpdatedAt(Instant.now());
        productRepository.save(product);
    }
}
