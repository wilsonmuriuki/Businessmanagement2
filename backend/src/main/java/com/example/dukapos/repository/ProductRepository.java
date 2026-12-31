package com.example.dukapos.repository;

import com.example.dukapos.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {
    Optional<Product> findByIdAndBusinessId(UUID id, UUID businessId);
    Optional<Product> findByBarcodeAndBusinessIdAndIsArchivedFalse(String barcode, UUID businessId);
    boolean existsByBarcodeAndBusinessIdAndIsArchivedFalse(String barcode, UUID businessId);
    List<Product> findByBusinessIdAndUpdatedAtAfter(UUID businessId, Instant since);
}
