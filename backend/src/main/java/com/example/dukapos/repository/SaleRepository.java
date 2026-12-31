package com.example.dukapos.repository;

import com.example.dukapos.model.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SaleRepository extends JpaRepository<Sale, UUID> {
    Optional<Sale> findByClientOperationId(UUID clientOperationId);
    long countByBusinessId(UUID businessId);
    List<Sale> findByBusinessIdAndSoldAtAfter(UUID businessId, Instant since);
}
