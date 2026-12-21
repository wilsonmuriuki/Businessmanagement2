package com.example.dukapos.repository;

import com.example.dukapos.model.SyncOperationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface SyncOperationLogRepository extends JpaRepository<SyncOperationLog, UUID> {
    Optional<SyncOperationLog> findByClientOperationId(UUID clientOperationId);
}
