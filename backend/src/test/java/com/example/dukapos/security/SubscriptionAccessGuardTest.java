package com.example.dukapos.security;

import com.example.dukapos.model.Business;
import com.example.dukapos.model.BusinessSubscription;
import com.example.dukapos.repository.BusinessRepository;
import com.example.dukapos.repository.BusinessSubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class SubscriptionAccessGuardTest {

    @Autowired private SubscriptionAccessGuard accessGuard;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;

    private UUID businessId;

    @BeforeEach
    void setUp() {
        subscriptionRepository.deleteAll();
        businessRepository.deleteAll();

        Business b = new Business();
        b.setName("Guard Test Shop");
        b.setBusinessType("Duka");
        b.setLocation("Nairobi");
        b.setContactPhone("254700000000");
        b.setCreatedByUserId(UUID.randomUUID());
        b = businessRepository.save(b);
        businessId = b.getId();
    }

    @Test
    void testNoSubscriptionRowDeniedReadAndWrite() {
        assertThrows(ResponseStatusException.class, () -> accessGuard.verifyReadAccess(businessId));
        assertThrows(ResponseStatusException.class, () -> accessGuard.verifyWriteAccess(businessId));
        assertFalse(accessGuard.canWrite(businessId));
    }

    @Test
    void testUnknownStatusDeniedReadAndWrite() {
        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(businessId);
        sub.setStatus("UNKNOWN_STATUS");
        subscriptionRepository.save(sub);

        assertThrows(ResponseStatusException.class, () -> accessGuard.verifyReadAccess(businessId));
        assertThrows(ResponseStatusException.class, () -> accessGuard.verifyWriteAccess(businessId));
    }

    @Test
    void testTrialingValidAndExpired() {
        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(businessId);
        sub.setStatus("TRIALING");
        sub.setTrialEndsAt(Instant.now().plus(5, ChronoUnit.DAYS));
        subscriptionRepository.save(sub);

        assertDoesNotThrow(() -> accessGuard.verifyReadAccess(businessId));
        assertDoesNotThrow(() -> accessGuard.verifyWriteAccess(businessId));

        sub.setTrialEndsAt(Instant.now().minus(1, ChronoUnit.DAYS));
        subscriptionRepository.save(sub);

        assertDoesNotThrow(() -> accessGuard.verifyReadAccess(businessId)); // read allowed for expired once-paid / trialing
        assertThrows(ResponseStatusException.class, () -> accessGuard.verifyWriteAccess(businessId));
    }

    @Test
    void testPastDueInsideAndOutsideGrace() {
        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(businessId);
        sub.setStatus("PAST_DUE");
        sub.setCurrentPeriodEnd(Instant.now().minus(1, ChronoUnit.DAYS));
        subscriptionRepository.save(sub);

        // Inside 3-day grace
        assertDoesNotThrow(() -> accessGuard.verifyWriteAccess(businessId));

        // Outside grace (5 days ago)
        sub.setCurrentPeriodEnd(Instant.now().minus(5, ChronoUnit.DAYS));
        subscriptionRepository.save(sub);
        assertThrows(ResponseStatusException.class, () -> accessGuard.verifyWriteAccess(businessId));
    }

    @Test
    void testActiveWithNullPeriodEndDeniedWrite() {
        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(businessId);
        sub.setStatus("ACTIVE");
        sub.setCurrentPeriodEnd(null);
        subscriptionRepository.save(sub);

        assertThrows(ResponseStatusException.class, () -> accessGuard.verifyWriteAccess(businessId));
    }

    @Test
    void testBillingExemptShopAllowedReadAndWrite() {
        Business b = businessRepository.findById(businessId).orElseThrow();
        b.setBillingExempt(true);
        businessRepository.save(b);

        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(businessId);
        sub.setStatus("PENDING_PAYMENT");
        subscriptionRepository.save(sub);

        assertDoesNotThrow(() -> accessGuard.verifyReadAccess(businessId));
        assertDoesNotThrow(() -> accessGuard.verifyWriteAccess(businessId));
        assertTrue(accessGuard.canWrite(businessId));
    }
}
