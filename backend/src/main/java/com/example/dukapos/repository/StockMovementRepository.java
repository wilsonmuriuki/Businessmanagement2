package com.example.dukapos.repository;

import com.example.dukapos.model.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {
    Optional<StockMovement> findByClientOperationId(UUID clientOperationId);
    List<StockMovement> findByBusinessIdAndCreatedAtAfter(UUID businessId, Instant since);
}
