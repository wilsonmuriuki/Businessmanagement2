package com.example.dukapos.controller;

import com.example.dukapos.dto.AuthDtos.LoginRequest;
import com.example.dukapos.dto.AuthDtos.RegisterRequest;
import com.example.dukapos.dto.SubscriptionDtos.MpesaWebhookPayload;
import com.example.dukapos.model.Business;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.BusinessSubscription;
import com.example.dukapos.model.User;
import com.example.dukapos.repository.*;
import com.example.dukapos.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "server.error.include-message=never",
        "server.error.include-stacktrace=never"
})
public class ProductionErrorResponseTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;
    @Autowired private BusinessMembershipRepository membershipRepository;
    @Autowired private JwtService jwtService;

    @BeforeEach
    void setUp() {
        subscriptionRepository.deleteAll();
        membershipRepository.deleteAll();
        businessRepository.deleteAll();
        tokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void testUnverifiedEmailLoginReturns403WithEmailNotVerifiedCode() throws Exception {
        User user = new User();
        user.setFullName("Unverified User");
        user.setEmail("unverified@example.com");
        user.setPasswordHash(new BCryptPasswordEncoder().encode("password123"));
        user.setEmailVerified(false);
        userRepository.save(user);

        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("unverified@example.com");
        loginReq.setPassword("password123");

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void testRegisterRequiresEmailVerification() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setFullName("Auto Verify User");
        req.setEmail("autoverify@example.com");
        req.setPassword("password123");

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));

        User user = userRepository.findByEmailIgnoreCase("autoverify@example.com").orElseThrow();
        Assertions.assertFalse(user.isEmailVerified(), "New registered user should have emailVerified=false");
    }

    @Test
    void testPendingPaymentShopReturns402WithPaymentRequiredCode() throws Exception {
        User user = new User();
        user.setFullName("Test Owner");
        user.setEmail("owner_prod_err@example.com");
        user.setPasswordHash("hash");
        user.setEmailVerified(true);
        user = userRepository.save(user);

        Business business = new Business();
        business.setName("Pending Shop");
        business.setBusinessType("Duka");
        business.setLocation("Nairobi");
        business.setContactPhone("254700000000");
        business.setCreatedByUserId(user.getId());
        business = businessRepository.save(business);

        BusinessMembership membership = new BusinessMembership();
        membership.setBusinessId(business.getId());
        membership.setUserId(user.getId());
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");
        membershipRepository.save(membership);

        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(business.getId());
        sub.setPlanCode("STANDARD_MONTHLY");
        sub.setStatus("PENDING_PAYMENT");
        subscriptionRepository.save(sub);

        String token = jwtService.generateAccessToken(user.getId(), user.getEmail());

        mockMvc.perform(get("/api/v1/businesses/" + business.getId() + "/dashboard")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("PAYMENT_REQUIRED")));
    }

    @Test
    void testValidationFailureOnRegisterReturns400WithDetails() throws Exception {
        RegisterRequest invalidReq = new RegisterRequest();
        invalidReq.setFullName("");
        invalidReq.setEmail("invalid-email-format");
        invalidReq.setPassword("123");

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void testWrongWebhookSecretReturns403WithForbiddenCode() throws Exception {
        MpesaWebhookPayload payload = new MpesaWebhookPayload();

        mockMvc.perform(post("/api/v1/billing/webhooks/mpesa/wrong_secret_123")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("Invalid webhook secret token")));
    }
}
