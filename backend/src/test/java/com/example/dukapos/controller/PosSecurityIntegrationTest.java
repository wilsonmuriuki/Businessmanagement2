package com.example.dukapos.controller;

import com.example.dukapos.dto.ProductDtos.CreateProductRequest;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import com.example.dukapos.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class PosSecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;
    @Autowired private BusinessMembershipRepository membershipRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private JwtService jwtService;

    private UUID userId;
    private String token;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        subscriptionRepository.deleteAll();
        membershipRepository.deleteAll();
        businessRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        tokenRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User();
        user.setFullName("Test Owner");
        user.setEmail("owner_sec@example.com");
        user.setPasswordHash("hash");
        user.setEmailVerified(true);
        user = userRepository.save(user);
        userId = user.getId();

        token = jwtService.generateAccessToken(userId, user.getEmail());
    }

    private UUID createShopWithSubscriptionStatus(String status, boolean isExempt) {
        Business business = new Business();
        business.setName("Sec Test Shop " + UUID.randomUUID().toString().substring(0, 5));
        business.setBusinessType("Duka");
        business.setLocation("Nairobi");
        business.setContactPhone("254700111222");
        business.setCreatedByUserId(userId);
        business.setBillingExempt(isExempt);
        business = businessRepository.save(business);

        BusinessMembership membership = new BusinessMembership();
        membership.setBusinessId(business.getId());
        membership.setUserId(userId);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");
        membershipRepository.save(membership);

        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(business.getId());
        sub.setPlanCode("STANDARD_MONTHLY");
        sub.setStatus(status);
        sub.setMonthlyAmount(new BigDecimal("300.00"));
        sub.setCurrencyCode("KES");
        if ("ACTIVE".equals(status)) {
            sub.setCurrentPeriodStart(Instant.now());
            sub.setCurrentPeriodEnd(Instant.now().plus(30, ChronoUnit.DAYS));
        } else {
            sub.setCurrentPeriodStart(null);
            sub.setCurrentPeriodEnd(null);
        }
        subscriptionRepository.save(sub);

        return business.getId();
    }

    @Test
    void testPendingPaymentShopDeniedReadsAndWrites() throws Exception {
        UUID shopId = createShopWithSubscriptionStatus("PENDING_PAYMENT", false);

        // GET dashboard -> 402
        mockMvc.perform(get("/api/v1/businesses/" + shopId + "/dashboard")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isPaymentRequired());

        // POST product -> 402
        CreateProductRequest pReq = new CreateProductRequest();
        pReq.setName("Test Product");
        pReq.setCategory("General");
        pReq.setSellingPrice(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/v1/businesses/" + shopId + "/products")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pReq)))
                .andExpect(status().isPaymentRequired());
    }

    @Test
    void testBillingExemptShopAllowedReadsAndWrites() throws Exception {
        UUID shopId = createShopWithSubscriptionStatus("PENDING_PAYMENT", true);

        // GET dashboard -> 200
        mockMvc.perform(get("/api/v1/businesses/" + shopId + "/dashboard")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // POST product -> 201
        CreateProductRequest pReq = new CreateProductRequest();
        pReq.setName("Exempt Product");
        pReq.setCategory("General");
        pReq.setSellingPrice(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/v1/businesses/" + shopId + "/products")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pReq)))
                .andExpect(status().isCreated());
    }

    @Test
    void testActiveShopAllowedReadsAndWrites() throws Exception {
        UUID shopId = createShopWithSubscriptionStatus("ACTIVE", false);

        // GET dashboard -> 200
        mockMvc.perform(get("/api/v1/businesses/" + shopId + "/dashboard")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // POST product -> 201
        CreateProductRequest pReq = new CreateProductRequest();
        pReq.setName("Active Product");
        pReq.setCategory("General");
        pReq.setSellingPrice(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/v1/businesses/" + shopId + "/products")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pReq)))
                .andExpect(status().isCreated());
    }
}
