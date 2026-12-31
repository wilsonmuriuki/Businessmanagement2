package com.example.dukapos.repository;

import com.example.dukapos.model.BusinessMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BusinessMembershipRepository extends JpaRepository<BusinessMembership, UUID> {
    List<BusinessMembership> findAllByUserIdAndStatus(UUID userId, String status);
    List<BusinessMembership> findAllByUserId(UUID userId);
    Optional<BusinessMembership> findByBusinessIdAndUserIdAndStatus(UUID businessId, UUID userId, String status);
    Optional<BusinessMembership> findByBusinessIdAndUserId(UUID businessId, UUID userId);
}
