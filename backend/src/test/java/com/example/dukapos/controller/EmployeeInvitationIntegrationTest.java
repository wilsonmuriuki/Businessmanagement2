package com.example.dukapos.controller;

import com.example.dukapos.dto.EmployeeDtos.AcceptInvitationRequest;
import com.example.dukapos.dto.EmployeeDtos.CreateInvitationRequest;
import com.example.dukapos.model.Business;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.BusinessSubscription;
import com.example.dukapos.model.User;
import com.example.dukapos.repository.*;
import com.example.dukapos.security.JwtService;
import com.example.dukapos.service.EmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class EmployeeInvitationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessMembershipRepository membershipRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;
    @Autowired private EmployeeInvitationRepository invitationRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @MockBean private EmailService emailService;

    private User employee;
    private Business business;
    private String ownerToken;
    private String employeeToken;

    @BeforeEach
    void setUp() {
        invitationRepository.deleteAll();
        subscriptionRepository.deleteAll();
        membershipRepository.deleteAll();
        businessRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        tokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
        reset(emailService);

        User owner = new User();
        owner.setFullName("Shop Owner");
        owner.setEmail("owner_invite@example.com");
        owner.setPasswordHash(passwordEncoder.encode("password123"));
        owner.setEmailVerified(true);
        owner = userRepository.save(owner);

        employee = new User();
        employee.setFullName("Shop Employee");
        employee.setEmail("employee_invite@example.com");
        employee.setPasswordHash(passwordEncoder.encode("password123"));
        employee.setEmailVerified(true);
        employee = userRepository.save(employee);

        business = new Business();
        business.setName("Test Duka");
        business.setBusinessType("Duka");
        business.setLocation("Nairobi");
        business.setContactPhone("254700000000");
        business.setCreatedByUserId(owner.getId());
        business = businessRepository.save(business);

        BusinessMembership ownerMem = new BusinessMembership();
        ownerMem.setBusinessId(business.getId());
        ownerMem.setUserId(owner.getId());
        ownerMem.setRole("OWNER");
        ownerMem.setStatus("ACTIVE");
        membershipRepository.save(ownerMem);

        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(business.getId());
        sub.setPlanCode("STANDARD_MONTHLY");
        sub.setStatus("ACTIVE");
        sub.setMonthlyAmount(new BigDecimal("300.00"));
        sub.setCurrencyCode("KES");
        sub.setCurrentPeriodStart(Instant.now());
        sub.setCurrentPeriodEnd(Instant.now().plus(30, ChronoUnit.DAYS));
        subscriptionRepository.save(sub);

        ownerToken = jwtService.generateAccessToken(owner.getId(), owner.getEmail());
        employeeToken = jwtService.generateAccessToken(employee.getId(), employee.getEmail());
    }

    @Test
    void testSendInviteByOwnerTriggersEmailAndAcceptSucceeds() throws Exception {
        CreateInvitationRequest req = new CreateInvitationRequest();
        req.setEmail("employee_invite@example.com");
        req.setRole("EMPLOYEE");

        // 1. Owner sends invite
        mockMvc.perform(post("/api/v1/businesses/" + business.getId() + "/invitations")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));

        // Verify email service called
        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(1)).sendInvitationEmail(eq("employee_invite@example.com"), eq("Test Duka"), eq("EMPLOYEE"), linkCaptor.capture());
        String inviteLink = linkCaptor.getValue();
        assertNotNull(inviteLink);
        assertTrue(inviteLink.contains("token="));

        String token = inviteLink.substring(inviteLink.indexOf("token=") + 6);

        // 2. Employee accepts invitation
        AcceptInvitationRequest acceptReq = new AcceptInvitationRequest();
        acceptReq.setToken(token);

        mockMvc.perform(post("/api/v1/invitations/accept")
                .header("Authorization", "Bearer " + employeeToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(acceptReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Verify employee is now a member of the business
        boolean isMember = membershipRepository.findAll().stream()
                .anyMatch(m -> m.getBusinessId().equals(business.getId()) && m.getUserId().equals(employee.getId()) && "EMPLOYEE".equals(m.getRole()));
        assertTrue(isMember);
    }

    @Test
    void testNonOwnerCannotSendInvitation() throws Exception {
        CreateInvitationRequest req = new CreateInvitationRequest();
        req.setEmail("other@example.com");
        req.setRole("EMPLOYEE");

        mockMvc.perform(post("/api/v1/businesses/" + business.getId() + "/invitations")
                .header("Authorization", "Bearer " + employeeToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }
}
