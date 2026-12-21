package com.example.dukapos.repository;

import com.example.dukapos.model.EmployeeInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmployeeInvitationRepository extends JpaRepository<EmployeeInvitation, UUID> {
    Optional<EmployeeInvitation> findByTokenHash(String tokenHash);
    List<EmployeeInvitation> findAllByBusinessIdAndRevokedAtIsNullAndAcceptedAtIsNull(UUID businessId);
    boolean existsByBusinessIdAndInvitedEmailIgnoreCaseAndRevokedAtIsNullAndAcceptedAtIsNull(UUID businessId, String invitedEmail);
}
