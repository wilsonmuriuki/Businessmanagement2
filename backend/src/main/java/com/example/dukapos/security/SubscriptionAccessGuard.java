package com.example.dukapos.security;

import com.example.dukapos.model.Business;
import com.example.dukapos.model.BusinessSubscription;
import com.example.dukapos.repository.BusinessRepository;
import com.example.dukapos.repository.BusinessSubscriptionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Component
public class SubscriptionAccessGuard {

    private final BusinessRepository businessRepository;
    private final BusinessSubscriptionRepository subscriptionRepository;

    private static final List<String> KNOWN_STATUSES = Arrays.asList("ACTIVE", "PAST_DUE", "EXPIRED", "CANCELLED", "TRIALING");

    @Value("${app.subscription.past-due-grace-days:3}")
    private long graceDays = 3;

    public SubscriptionAccessGuard(BusinessRepository businessRepository,
                                    BusinessSubscriptionRepository subscriptionRepository) {
        this.businessRepository = businessRepository;
        this.subscriptionRepository = subscriptionRepository;
    }

    public void setGraceDays(long graceDays) {
        this.graceDays = graceDays;
    }

    public boolean canWrite(UUID businessId) {
        try {
            verifyWriteAccess(businessId);
            return true;
        } catch (ResponseStatusException e) {
            return false;
        }
    }

    public void verifyReadAccess(UUID businessId) {
        Business business = businessRepository.findById(businessId).orElse(null);
        if (business != null && business.isBillingExempt()) {
            return;
        }

        BusinessSubscription sub = subscriptionRepository.findByBusinessId(businessId).orElse(null);
        if (sub == null) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED: No subscription found for shop.");
        }

        String status = sub.getStatus();
        if (status == null || status.isBlank() || !KNOWN_STATUSES.contains(status) || "PENDING_PAYMENT".equals(status)) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED: Shop payment is pending or status unrecognized. Please pay to access your shop.");
        }
    }

    public void verifyWriteAccess(UUID businessId) {
        Business business = businessRepository.findById(businessId).orElse(null);
        if (business != null && business.isBillingExempt()) {
            return;
        }

        BusinessSubscription sub = subscriptionRepository.findByBusinessId(businessId).orElse(null);
        if (sub == null) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED: No subscription found for shop.");
        }

        String status = sub.getStatus();
        Instant now = Instant.now();

        if (status == null || status.isBlank() || !KNOWN_STATUSES.contains(status) || "PENDING_PAYMENT".equals(status)) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED: Shop payment is pending or status unrecognized. Please pay to write data.");
        }

        if ("TRIALING".equals(status)) {
            if (sub.getTrialEndsAt() == null || now.isAfter(sub.getTrialEndsAt())) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "SUBSCRIPTION_EXPIRED: Trial period ended. Please pay to write data.");
            }
            return;
        }

        if ("ACTIVE".equals(status)) {
            Instant periodEnd = sub.getCurrentPeriodEnd();
            if (periodEnd == null) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "SUBSCRIPTION_EXPIRED: Active subscription has no period end date.");
            }
            if (now.isAfter(periodEnd)) {
                Instant graceEnd = periodEnd.plus(graceDays, ChronoUnit.DAYS);
                if (now.isAfter(graceEnd)) {
                    throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "SUBSCRIPTION_EXPIRED: Subscription period and grace period elapsed. Please renew.");
                }
            }
            return;
        }

        if ("PAST_DUE".equals(status)) {
            Instant periodEnd = sub.getCurrentPeriodEnd();
            if (periodEnd == null) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "SUBSCRIPTION_EXPIRED: Past due subscription has no period end date.");
            }
            Instant graceEnd = periodEnd.plus(graceDays, ChronoUnit.DAYS);
            if (now.isAfter(graceEnd)) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "SUBSCRIPTION_EXPIRED: Grace period elapsed. Please renew.");
            }
            return;
        }

        throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_REQUIRED: Invalid or unrecognized subscription status.");
    }
}
