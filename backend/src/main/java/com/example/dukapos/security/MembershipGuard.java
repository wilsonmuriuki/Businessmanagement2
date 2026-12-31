package com.example.dukapos.security;

import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.repository.BusinessMembershipRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
public class MembershipGuard {

    private final BusinessMembershipRepository membershipRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MembershipGuard(BusinessMembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    public BusinessMembership verifyMembership(UUID businessId, UUID userId, String requiredPermissionOrRole) {
        BusinessMembership membership = membershipRepository
                .findByBusinessIdAndUserId(businessId, userId)
                .filter(m -> m.getStatus() != null && "ACTIVE".equalsIgnoreCase(m.getStatus().trim()))
                .orElseThrow(() -> new AccessDeniedException("Access denied: Not an active member of this business"));

        if ("OWNER".equals(membership.getRole())) {
            return membership;
        }

        if (requiredPermissionOrRole != null) {
            if ("OWNER".equals(requiredPermissionOrRole)) {
                throw new AccessDeniedException("Access denied: Owner role required");
            }
            try {
                Map<String, Object> perms = objectMapper.readValue(membership.getPermissionsJson(), Map.class);
                Object val = perms.get(requiredPermissionOrRole);
                if (val instanceof Boolean && (Boolean) val) {
                    return membership;
                }
            } catch (Exception ignored) {}
            throw new AccessDeniedException("Access denied: Required permission " + requiredPermissionOrRole + " not met");
        }

        return membership;
    }
}
