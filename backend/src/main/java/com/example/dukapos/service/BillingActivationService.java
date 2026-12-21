package com.example.dukapos.service;

import com.example.dukapos.model.BusinessSubscription;
import com.example.dukapos.model.SubscriptionInvoice;
import com.example.dukapos.repository.BusinessSubscriptionRepository;
import com.example.dukapos.repository.SubscriptionInvoiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class BillingActivationService {

    private static final Logger log = LoggerFactory.getLogger(BillingActivationService.class);

    private final SubscriptionInvoiceRepository invoiceRepository;
    private final BusinessSubscriptionRepository subscriptionRepository;

    public BillingActivationService(SubscriptionInvoiceRepository invoiceRepository,
                                     BusinessSubscriptionRepository subscriptionRepository) {
        this.invoiceRepository = invoiceRepository;
        this.subscriptionRepository = subscriptionRepository;
    }

    @Transactional
    public void markInvoiceFailed(UUID invoiceId) {
        invoiceRepository.findById(invoiceId).ifPresent(inv -> {
            if ("PENDING".equals(inv.getStatus())) {
                inv.setStatus("FAILED");
                invoiceRepository.save(inv);
            }
        });
    }

    @Transactional
    public boolean activateSubscriptionAtomic(UUID invoiceId, String providerReceiptNumber) {
        int rowsUpdated = invoiceRepository.updateInvoiceStatusToPaidIfPending(invoiceId, providerReceiptNumber, Instant.now());
        if (rowsUpdated == 0) {
            log.info("Idempotent webhook: invoice {} already processed or not pending", invoiceId);
            return false;
        }

        SubscriptionInvoice invoice = invoiceRepository.findById(invoiceId).orElseThrow();
        BusinessSubscription sub = subscriptionRepository.findByBusinessId(invoice.getBusinessId()).orElseThrow();
        sub.setStatus("ACTIVE");
        Instant currentEnd = sub.getCurrentPeriodEnd();
        Instant newPeriodStart = currentEnd != null && currentEnd.isAfter(Instant.now()) ? currentEnd : invoice.getBillingPeriodStart();
        Instant newPeriodEnd = newPeriodStart.plus(30, ChronoUnit.DAYS);

        sub.setCurrentPeriodStart(newPeriodStart);
        sub.setCurrentPeriodEnd(newPeriodEnd);
        sub.setUpdatedAt(Instant.now());
        subscriptionRepository.save(sub);

        return true;
    }
}
