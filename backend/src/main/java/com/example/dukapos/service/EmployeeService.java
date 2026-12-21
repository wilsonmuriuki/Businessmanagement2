package com.example.dukapos.service;

import com.example.dukapos.dto.EmployeeDtos.*;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import com.example.dukapos.security.MembershipGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EmployeeService {

    private final EmployeeInvitationRepository invitationRepository;
    private final BusinessMembershipRepository membershipRepository;
    private final BusinessRepository businessRepository;
    private final UserRepository userRepository;
    private final MembershipGuard membershipGuard;
    private final EmailService emailService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.auth.dev-expose-tokens:true}")
    private boolean devExposeTokens;

    @Value("${app.auth.verification-token-ttl-hours:24}")
    private long inviteTtlHours;

    @Value("${app.public-base-url:https://businessmanagement2-production.up.railway.app}")
    private String publicBaseUrl;

    public EmployeeService(EmployeeInvitationRepository invitationRepository,
                           BusinessMembershipRepository membershipRepository,
                           BusinessRepository businessRepository,
                           UserRepository userRepository,
                           MembershipGuard membershipGuard,
                           EmailService emailService) {
        this.invitationRepository = invitationRepository;
        this.membershipRepository = membershipRepository;
        this.businessRepository = businessRepository;
        this.userRepository = userRepository;
        this.membershipGuard = membershipGuard;
        this.emailService = emailService;
    }

    private String generateRandomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Hex(String base) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(base.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Transactional
    public String createInvitation(UUID businessId, UUID userId, CreateInvitationRequest request) {
        membershipGuard.verifyMembership(businessId, userId, "OWNER");

        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Business not found"));

        String email = request.getEmail().toLowerCase().trim();
        if (invitationRepository.existsByBusinessIdAndInvitedEmailIgnoreCaseAndRevokedAtIsNullAndAcceptedAtIsNull(businessId, email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pending invitation already exists for this email");
        }

        String rawToken = generateRandomToken();
        String tokenHash = sha256Hex(rawToken);

        String permsJson = "{}";
        try {
            if (request.getPermissions() != null) {
                permsJson = objectMapper.writeValueAsString(request.getPermissions());
            }
        } catch (Exception ignored) {}

        EmployeeInvitation inv = new EmployeeInvitation();
        inv.setBusinessId(businessId);
        inv.setInvitedEmail(email);
        inv.setRole(request.getRole() != null ? request.getRole() : "EMPLOYEE");
        inv.setPermissionsJson(permsJson);
        inv.setTokenHash(tokenHash);
        inv.setInvitedByUserId(userId);
        inv.setExpiresAt(Instant.now().plus(inviteTtlHours, ChronoUnit.HOURS));
        invitationRepository.save(inv);

        String link = publicBaseUrl + "/api/v1/invitations/accept?token=" + rawToken;
        emailService.sendInvitationEmail(email, business.getName(), inv.getRole(), link);

        return devExposeTokens ? rawToken : "Invitation sent";
    }

    public List<InvitationResponse> getInvitations(UUID businessId, UUID userId) {
        membershipGuard.verifyMembership(businessId, userId, "OWNER");
        return invitationRepository.findAllByBusinessIdAndRevokedAtIsNullAndAcceptedAtIsNull(businessId)
                .stream().map(i -> new InvitationResponse(
                        i.getId(), i.getBusinessId(), i.getInvitedEmail(), i.getRole(), i.getExpiresAt(), i.getCreatedAt()
                )).collect(Collectors.toList());
    }

    @Transactional
    public void revokeInvitation(UUID businessId, UUID invitationId, UUID userId) {
        membershipGuard.verifyMembership(businessId, userId, "OWNER");
        EmployeeInvitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        if (!inv.getBusinessId().equals(businessId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invitation does not belong to this business");
        }
        inv.setRevokedAt(Instant.now());
        invitationRepository.save(inv);
    }

    @Transactional
    public void acceptInvitation(UUID userId, AcceptInvitationRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Email must be verified before accepting invitation");
        }

        String tokenHash = sha256Hex(request.getToken());
        EmployeeInvitation inv = invitationRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid invitation token"));

        if (inv.getAcceptedAt() != null || inv.getRevokedAt() != null || inv.getExpiresAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invitation is expired, revoked, or already used");
        }

        if (!inv.getInvitedEmail().equalsIgnoreCase(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invited email does not match user email");
        }

        inv.setAcceptedAt(Instant.now());
        invitationRepository.save(inv);

        BusinessMembership membership = new BusinessMembership();
        membership.setBusinessId(inv.getBusinessId());
        membership.setUserId(user.getId());
        membership.setRole(inv.getRole());
        membership.setPermissionsJson(inv.getPermissionsJson());
        membership.setStatus("ACTIVE");
        membershipRepository.save(membership);
    }

    public List<TeamMemberResponse> getMembers(UUID businessId, UUID userId) {
        membershipGuard.verifyMembership(businessId, userId, null);
        return membershipRepository.findAll().stream()
                .filter(m -> m.getBusinessId().equals(businessId))
                .map(m -> {
                    User u = userRepository.findById(m.getUserId()).orElse(null);
                    String name = u != null ? u.getFullName() : "User";
                    String email = u != null ? u.getEmail() : "";
                    return new TeamMemberResponse(m.getUserId(), name, email, m.getRole(), m.getPermissionsJson(), m.getStatus(), m.getJoinedAt());
                }).collect(Collectors.toList());
    }

    @Transactional
    public void updateMember(UUID businessId, UUID targetUserId, UUID userId, UpdateMemberRequest request) {
        membershipGuard.verifyMembership(businessId, userId, "OWNER");

        BusinessMembership targetMembership = membershipRepository.findAll().stream()
                .filter(m -> m.getBusinessId().equals(businessId) && m.getUserId().equals(targetUserId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found"));

        if ("OWNER".equals(targetMembership.getRole())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot modify or suspend the business OWNER");
        }

        if (request.getStatus() != null) {
            targetMembership.setStatus(request.getStatus().toUpperCase());
        }
        if (request.getPermissions() != null) {
            try {
                targetMembership.setPermissionsJson(objectMapper.writeValueAsString(request.getPermissions()));
            } catch (Exception ignored) {}
        }
        targetMembership.setUpdatedAt(Instant.now());
        membershipRepository.save(targetMembership);
    }
}
