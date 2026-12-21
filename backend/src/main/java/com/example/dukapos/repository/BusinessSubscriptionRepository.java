package com.example.dukapos.repository;

import com.example.dukapos.model.BusinessSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface BusinessSubscriptionRepository extends JpaRepository<BusinessSubscription, UUID> {
    Optional<BusinessSubscription> findByBusinessId(UUID businessId);
}
