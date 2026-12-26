package com.example.dukapos.repository;

import com.example.dukapos.model.MpesaTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MpesaTransactionRepository extends JpaRepository<MpesaTransaction, UUID> {
    Optional<MpesaTransaction> findByMpesaReceiptNumber(String mpesaReceiptNumber);

    List<MpesaTransaction> findByBusinessIdAndStatusAndCreatedAtAfterOrderByMpesaTimestampDesc(
            UUID businessId, String status, Instant after);

    List<MpesaTransaction> findByBusinessIdAndStatusAndAmountAndCreatedAtAfterOrderByMpesaTimestampDesc(
            UUID businessId, String status, BigDecimal amount, Instant after);

    @Modifying
    @Query("UPDATE MpesaTransaction m SET m.status = 'MATCHED', m.matchedReceiptId = :saleId WHERE m.mpesaReceiptNumber = :code AND m.status = 'UNMATCHED' AND m.businessId = :businessId")
    int claimTransactionByCodeAtomically(@Param("code") String code, @Param("saleId") UUID saleId, @Param("businessId") UUID businessId);
}
