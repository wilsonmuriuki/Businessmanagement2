package com.example.dukapos.repository;

import com.example.dukapos.model.SubscriptionInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionInvoiceRepository extends JpaRepository<SubscriptionInvoice, UUID> {
    List<SubscriptionInvoice> findAllByBusinessIdOrderByCreatedAtDesc(UUID businessId);
    Optional<SubscriptionInvoice> findByCheckoutRequestId(String checkoutRequestId);
    Optional<SubscriptionInvoice> findByProviderReceiptNumber(String providerReceiptNumber);

    @Modifying
    @Query("UPDATE SubscriptionInvoice i SET i.status = 'PAID', i.providerReceiptNumber = :receipt, i.paidAt = :paidAt WHERE i.id = :id AND i.status = 'PENDING'")
    int updateInvoiceStatusToPaidIfPending(UUID id, String receipt, Instant paidAt);
}
