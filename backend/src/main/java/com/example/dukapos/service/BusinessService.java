package com.example.dukapos.service;

import com.example.dukapos.dto.BusinessDtos.*;
import com.example.dukapos.model.Business;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.BusinessSubscription;
import com.example.dukapos.repository.BusinessMembershipRepository;
import com.example.dukapos.repository.BusinessRepository;
import com.example.dukapos.repository.BusinessSubscriptionRepository;
import com.example.dukapos.security.MembershipGuard;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class BusinessService {

    private final BusinessRepository businessRepository;
    private final BusinessMembershipRepository membershipRepository;
    private final BusinessSubscriptionRepository subscriptionRepository;
    private final MembershipGuard membershipGuard;
    private final MpesaC2bService mpesaC2bService;

    public BusinessService(BusinessRepository businessRepository,
                           BusinessMembershipRepository membershipRepository,
                           BusinessSubscriptionRepository subscriptionRepository,
                           MembershipGuard membershipGuard,
                           MpesaC2bService mpesaC2bService) {
        this.businessRepository = businessRepository;
        this.membershipRepository = membershipRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.membershipGuard = membershipGuard;
        this.mpesaC2bService = mpesaC2bService;
    }

    @Transactional
    public BusinessDetailResponse createBusiness(UUID userId, CreateBusinessRequest request) {
        Business business = new Business();
        business.setName(request.getName());
        business.setBusinessType(request.getBusinessType());
        business.setLocation(request.getLocation());
        business.setContactPhone(request.getContactPhone());
        business.setCurrencyCode(request.getCurrencyCode() != null ? request.getCurrencyCode() : "KES");
        if (request.getTillNumber() != null) {
            business.setTillNumber(request.getTillNumber());
            business.setMpesaTillNumber(request.getTillNumber());
        }
        business.setCreatedByUserId(userId);
        businessRepository.save(business);

        BusinessMembership membership = new BusinessMembership();
        membership.setBusinessId(business.getId());
        membership.setUserId(userId);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");
        membershipRepository.save(membership);

        BusinessSubscription subscription = new BusinessSubscription();
        subscription.setBusinessId(business.getId());
        subscription.setPlanCode("STANDARD_MONTHLY");
        subscription.setStatus("PENDING_PAYMENT");
        subscription.setMonthlyAmount(new BigDecimal("300.00"));
        subscription.setCurrencyCode(business.getCurrencyCode());
        subscription.setTrialEndsAt(null);
        subscription.setCurrentPeriodStart(null);
        subscription.setCurrentPeriodEnd(null);
        subscriptionRepository.save(subscription);

        SubscriptionSummary subSummary = new SubscriptionSummary(
                subscription.getId(),
                subscription.getPlanCode(),
                subscription.getStatus(),
                subscription.getMonthlyAmount(),
                subscription.getCurrencyCode(),
                subscription.getTrialEndsAt(),
                subscription.getCurrentPeriodEnd()
        );

        return new BusinessDetailResponse(
                business.getId(),
                business.getName(),
                business.getBusinessType(),
                business.getLocation(),
                business.getContactPhone(),
                business.getCurrencyCode(),
                business.getTillNumber(),
                business.getMpesaStoreNumber(),
                business.getMpesaTillNumber(),
                business.getMpesaC2bStatus(),
                "OWNER",
                subSummary
        );
    }

    public List<BusinessDetailResponse> getUserBusinesses(UUID userId) {
        List<BusinessMembership> memberships = membershipRepository.findAllByUserId(userId).stream()
                .filter(m -> m.getStatus() != null && "ACTIVE".equalsIgnoreCase(m.getStatus().trim()))
                .collect(Collectors.toList());
        return memberships.stream().map(m -> {
            Business b = businessRepository.findById(m.getBusinessId()).orElseThrow();
            BusinessSubscription sub = subscriptionRepository.findByBusinessId(b.getId()).orElse(null);
            SubscriptionSummary subSummary = sub != null ? new SubscriptionSummary(
                    sub.getId(), sub.getPlanCode(), sub.getStatus(), sub.getMonthlyAmount(), sub.getCurrencyCode(), sub.getTrialEndsAt(), sub.getCurrentPeriodEnd()
            ) : null;

            return new BusinessDetailResponse(
                    b.getId(), b.getName(), b.getBusinessType(), b.getLocation(), b.getContactPhone(), b.getCurrencyCode(), b.getTillNumber(), b.getMpesaStoreNumber(), b.getMpesaTillNumber(), b.getMpesaC2bStatus(), m.getRole(), subSummary
            );
        }).collect(Collectors.toList());
    }

    public BusinessDetailResponse getBusinessDetail(UUID businessId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        Business b = businessRepository.findById(businessId).orElseThrow(() -> new IllegalArgumentException("Business not found"));
        BusinessSubscription sub = subscriptionRepository.findByBusinessId(businessId).orElse(null);
        SubscriptionSummary subSummary = sub != null ? new SubscriptionSummary(
                sub.getId(), sub.getPlanCode(), sub.getStatus(), sub.getMonthlyAmount(), sub.getCurrencyCode(), sub.getTrialEndsAt(), sub.getCurrentPeriodEnd()
        ) : null;

        return new BusinessDetailResponse(
                b.getId(), b.getName(), b.getBusinessType(), b.getLocation(), b.getContactPhone(), b.getCurrencyCode(), b.getTillNumber(), b.getMpesaStoreNumber(), b.getMpesaTillNumber(), b.getMpesaC2bStatus(), membership.getRole(), subSummary
        );
    }

    @Transactional
    public BusinessDetailResponse updateBusiness(UUID businessId, UUID userId, UpdateBusinessRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, "OWNER");
        Business b = businessRepository.findById(businessId).orElseThrow(() -> new IllegalArgumentException("Business not found"));

        if (request.getName() != null) b.setName(request.getName());
        if (request.getBusinessType() != null) b.setBusinessType(request.getBusinessType());
        if (request.getLocation() != null) b.setLocation(request.getLocation());
        if (request.getContactPhone() != null) b.setContactPhone(request.getContactPhone());
        if (request.getCurrencyCode() != null) b.setCurrencyCode(request.getCurrencyCode());
        if (request.getTillNumber() != null) {
            b.setTillNumber(request.getTillNumber());
            b.setMpesaTillNumber(request.getTillNumber());
        }
        b.setUpdatedAt(Instant.now());
        businessRepository.save(b);

        BusinessSubscription sub = subscriptionRepository.findByBusinessId(businessId).orElse(null);
        SubscriptionSummary subSummary = sub != null ? new SubscriptionSummary(
                sub.getId(), sub.getPlanCode(), sub.getStatus(), sub.getMonthlyAmount(), sub.getCurrencyCode(), sub.getTrialEndsAt(), sub.getCurrentPeriodEnd()
        ) : null;

        return new BusinessDetailResponse(
                b.getId(), b.getName(), b.getBusinessType(), b.getLocation(), b.getContactPhone(), b.getCurrencyCode(), b.getTillNumber(), b.getMpesaStoreNumber(), b.getMpesaTillNumber(), b.getMpesaC2bStatus(), membership.getRole(), subSummary
        );
    }

    @Transactional
    public BusinessDetailResponse updateMpesaSettings(UUID businessId, UUID userId, MpesaSettingsRequest request) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, "OWNER");
        Business b = businessRepository.findById(businessId).orElseThrow(() -> new IllegalArgumentException("Business not found"));

        String newStoreNum = request.getMpesaStoreNumber() != null ? request.getMpesaStoreNumber().trim() : "";
        String newTillNum = request.getMpesaTillNumber() != null ? request.getMpesaTillNumber().trim() : "";

        if (!newStoreNum.matches("^\\d{5,10}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Store number must be digits only, 5 to 10 characters");
        }
        if (!newTillNum.matches("^\\d{5,10}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Till number must be digits only, 5 to 10 characters");
        }

        // Check if another shop holds this store number
        Optional<Business> existingWithStore = businessRepository.findAll().stream()
                .filter(other -> other.getMpesaStoreNumber() != null && other.getMpesaStoreNumber().equals(newStoreNum) && !other.getId().equals(businessId))
                .findFirst();
        if (existingWithStore.isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Store number " + newStoreNum + " is already registered by another shop");
        }

        boolean storeChanged = b.getMpesaStoreNumber() == null || !b.getMpesaStoreNumber().equals(newStoreNum);

        b.setMpesaStoreNumber(newStoreNum);
        b.setMpesaTillNumber(newTillNum);
        b.setTillNumber(newTillNum);
        b.setUpdatedAt(Instant.now());
        businessRepository.save(b);

        if (storeChanged || !"ACTIVE".equalsIgnoreCase(b.getMpesaC2bStatus())) {
            mpesaC2bService.registerC2bUrlForBusiness(b);
        }

        BusinessSubscription sub = subscriptionRepository.findByBusinessId(businessId).orElse(null);
        SubscriptionSummary subSummary = sub != null ? new SubscriptionSummary(
                sub.getId(), sub.getPlanCode(), sub.getStatus(), sub.getMonthlyAmount(), sub.getCurrencyCode(), sub.getTrialEndsAt(), sub.getCurrentPeriodEnd()
        ) : null;

        return new BusinessDetailResponse(
                b.getId(), b.getName(), b.getBusinessType(), b.getLocation(), b.getContactPhone(), b.getCurrencyCode(), b.getTillNumber(), b.getMpesaStoreNumber(), b.getMpesaTillNumber(), b.getMpesaC2bStatus(), membership.getRole(), subSummary
        );
    }
}
