package com.example.dukapos.repository;

import com.example.dukapos.model.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {
    Optional<StockMovement> findByClientOperationId(UUID clientOperationId);
}
