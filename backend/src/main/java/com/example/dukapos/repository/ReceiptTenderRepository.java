package com.example.dukapos.repository;

import com.example.dukapos.model.ReceiptTender;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReceiptTenderRepository extends JpaRepository<ReceiptTender, UUID> {
    List<ReceiptTender> findBySaleId(UUID saleId);
    boolean existsByBusinessIdAndMpesaReceiptCode(UUID businessId, String mpesaReceiptCode);
    Optional<ReceiptTender> findByMpesaReceiptCode(String mpesaReceiptCode);
    boolean existsByMpesaReceiptCode(String mpesaReceiptCode);
}
