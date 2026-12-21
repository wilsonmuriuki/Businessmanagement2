package com.example.dukapos.controller;

import com.example.dukapos.dto.ApiResponse;
import com.example.dukapos.dto.ProductDtos.*;
import com.example.dukapos.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/businesses/{businessId}/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductResponse>> createProduct(
            Authentication authentication,
            @PathVariable UUID businessId,
            @Valid @RequestBody CreateProductRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        ProductResponse response = productService.createProduct(businessId, userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Product created successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getProducts(
            Authentication authentication,
            @PathVariable UUID businessId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean lowStockOnly,
            @RequestParam(required = false) Boolean includeArchived
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        List<ProductResponse> products = productService.getProducts(businessId, userId, search, category, lowStockOnly, includeArchived);
        return ResponseEntity.ok(ApiResponse.success("Products fetched successfully", products));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ApiResponse<ProductResponse>> getProductById(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable UUID productId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        ProductResponse response = productService.getProductById(businessId, productId, userId);
        return ResponseEntity.ok(ApiResponse.success("Product fetched successfully", response));
    }

    @GetMapping("/by-barcode/{barcode}")
    public ResponseEntity<ApiResponse<ProductResponse>> getProductByBarcode(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable String barcode
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        ProductResponse response = productService.getProductByBarcode(businessId, barcode, userId);
        return ResponseEntity.ok(ApiResponse.success("Product fetched successfully", response));
    }

    @PatchMapping("/{productId}")
    public ResponseEntity<ApiResponse<ProductResponse>> updateProduct(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable UUID productId,
            @RequestBody UpdateProductRequest request
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        ProductResponse response = productService.updateProduct(businessId, productId, userId, request);
        return ResponseEntity.ok(ApiResponse.success("Product updated successfully", response));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<ApiResponse<Void>> archiveProduct(
            Authentication authentication,
            @PathVariable UUID businessId,
            @PathVariable UUID productId
    ) {
        UUID userId = UUID.fromString((String) authentication.getPrincipal());
        productService.archiveProduct(businessId, productId, userId);
        return ResponseEntity.ok(ApiResponse.success("Product archived successfully", null));
    }
}
