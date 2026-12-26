package com.example.dukapos.controller;

import com.example.dukapos.dto.SalesDtos.*;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class MpesaRoutingAndMatchingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;
    @Autowired private BusinessMembershipRepository membershipRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private MpesaTransactionRepository mpesaTransactionRepository;
    @Autowired private JwtService jwtService;

    private UUID userId;
    private String token;
    private final String secret = "dev-only-c2b-webhook-secret-1234567890";

    @BeforeEach
    void setUp() {
        mpesaTransactionRepository.deleteAll();
        productRepository.deleteAll();
        subscriptionRepository.deleteAll();
        membershipRepository.deleteAll();
        businessRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User();
        user.setFullName("C2B Test Owner");
        user.setEmail("c2b_owner@example.com");
        user.setPasswordHash("hash");
        user.setEmailVerified(true);
        user = userRepository.save(user);
        userId = user.getId();
        token = jwtService.generateAccessToken(userId, user.getEmail());
    }

    private UUID createActiveShop(String name, String storeNum, String tillNum) {
        Business business = new Business();
        business.setName(name);
        business.setBusinessType("Duka");
        business.setLocation("Nairobi");
        business.setContactPhone("254700000000");
        business.setCreatedByUserId(userId);
        business.setBillingExempt(true);
        business.setMpesaStoreNumber(storeNum);
        business.setMpesaTillNumber(tillNum);
        business.setTillNumber(tillNum);
        business.setMpesaC2bStatus("ACTIVE");
        business = businessRepository.save(business);

        BusinessMembership membership = new BusinessMembership();
        membership.setBusinessId(business.getId());
        membership.setUserId(userId);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");
        membershipRepository.save(membership);

        return business.getId();
    }

    @Test
    void test1_PaymentsToStoreAAndBRouteOnlyToThemselves() throws Exception {
        UUID shopA = createActiveShop("Shop A", "174379", "300100");
        UUID shopB = createActiveShop("Shop B", "174380", "300200");

        Map<String, Object> payloadA = Map.of(
                "TransID", "TA111111",
                "TransAmount", "500.00",
                "BusinessShortCode", "174379",
                "MSISDN", "254711111111",
                "FirstName", "Alice"
        );
        mockMvc.perform(post("/api/v1/payments/c2b/" + secret + "/confirmation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payloadA)))
                .andExpect(status().isOk());

        Map<String, Object> payloadB = Map.of(
                "TransID", "TB222222",
                "TransAmount", "800.00",
                "BusinessShortCode", "174380",
                "MSISDN", "254722222222",
                "FirstName", "Bob"
        );
        mockMvc.perform(post("/api/v1/payments/c2b/" + secret + "/confirmation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payloadB)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/businesses/" + shopA + "/mpesa/transactions/unmatched?includeAll=true")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.mpesaReceiptNumber == 'TA111111')]").exists())
                .andExpect(jsonPath("$.data[?(@.mpesaReceiptNumber == 'TB222222')]").doesNotExist());
    }

    @Test
    void test2_TillNumberEqualtoAnotherStoreNumberCapturesNothing() throws Exception {
        UUID shopA = createActiveShop("Shop A", "174379", "300100");
        UUID shopB = createActiveShop("Shop B", "174380", "174379");

        Map<String, Object> payload = Map.of(
                "TransID", "TILLPAY999",
                "TransAmount", "300.00",
                "BusinessShortCode", "174379",
                "MSISDN", "254733333333"
        );
        mockMvc.perform(post("/api/v1/payments/c2b/" + secret + "/confirmation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/businesses/" + shopB + "/mpesa/transactions/unmatched?includeAll=true")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void test3_UnknownAndNonActiveStoreNumbersGiveResultCode0AndNoBusinessId() throws Exception {
        Map<String, Object> payload = Map.of(
                "TransID", "UNK999999",
                "TransAmount", "150.00",
                "BusinessShortCode", "999999",
                "MSISDN", "254744444444"
        );
        mockMvc.perform(post("/api/v1/payments/c2b/" + secret + "/confirmation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ResultCode").value(0));

        MpesaTransaction tx = mpesaTransactionRepository.findByMpesaReceiptNumber("UNK999999").orElseThrow();
        assertNull(tx.getBusinessId());
    }

    @Test
    void test4_WrongWebhookSecretReturns404() throws Exception {
        Map<String, Object> payload = Map.of("TransID", "SEC123456", "TransAmount", "100.00");
        mockMvc.perform(post("/api/v1/payments/c2b/wrong_secret/confirmation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound());
    }

    @Test
    void test5_ShopBCannotClaimShopAPricedOrNullBusinessIdReceiptCode() throws Exception {
        UUID shopA = createActiveShop("Shop A", "174379", "300100");
        UUID shopB = createActiveShop("Shop B", "174380", "300200");

        MpesaTransaction txA = new MpesaTransaction();
        txA.setMpesaReceiptNumber("TXA_ONLY_123");
        txA.setBusinessId(shopA);
        txA.setAmount(new BigDecimal("100.00"));
        txA.setStatus("UNMATCHED");
        txA.setMpesaTimestamp(Instant.now());
        mpesaTransactionRepository.save(txA);

        Product product = new Product();
        product.setBusinessId(shopB);
        product.setName("Item B");
        product.setCategory("General");
        product.setSellingPrice(new BigDecimal("100.00"));
        product = productRepository.save(product);

        CompleteSaleRequest req = new CompleteSaleRequest();
        req.setPaymentMethod("MPESA");
        req.setMpesaReceiptCode("TXA_ONLY_123");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(product.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        req.setItems(List.of(itemReq));

        mockMvc.perform(post("/api/v1/businesses/" + shopB + "/sales")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void test6_ManualCodeWithNoCallbackCompletesSale() throws Exception {
        UUID shopB = createActiveShop("Shop B", "174380", "300200");

        Product product = new Product();
        product.setBusinessId(shopB);
        product.setName("Item Manual");
        product.setCategory("General");
        product.setSellingPrice(new BigDecimal("250.00"));
        product = productRepository.save(product);

        CompleteSaleRequest req = new CompleteSaleRequest();
        req.setPaymentMethod("MPESA");
        req.setMpesaReceiptCode("MANUAL_CODE_XYZ");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(product.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        req.setItems(List.of(itemReq));

        mockMvc.perform(post("/api/v1/businesses/" + shopB + "/sales")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    void test7_ShopBTypingShopACodeFirstDoesNotBlockShopA() throws Exception {
        UUID shopA = createActiveShop("Shop A", "174379", "300100");
        UUID shopB = createActiveShop("Shop B", "174380", "300200");

        MpesaTransaction txA = new MpesaTransaction();
        txA.setMpesaReceiptNumber("SHARED_CODE_888");
        txA.setBusinessId(shopA);
        txA.setAmount(new BigDecimal("400.00"));
        txA.setStatus("UNMATCHED");
        txA.setMpesaTimestamp(Instant.now());
        mpesaTransactionRepository.save(txA);

        Product productB = new Product();
        productB.setBusinessId(shopB);
        productB.setName("Item B");
        productB.setCategory("General");
        productB.setSellingPrice(new BigDecimal("400.00"));
        productB = productRepository.save(productB);

        CompleteSaleRequest reqB = new CompleteSaleRequest();
        reqB.setPaymentMethod("MPESA");
        reqB.setMpesaReceiptCode("SHARED_CODE_888");
        SaleItemRequest itemB = new SaleItemRequest();
        itemB.setProductId(productB.getId());
        itemB.setQuantity(new BigDecimal("1.00"));
        itemB.setUnit("UNIT");
        reqB.setItems(List.of(itemB));

        mockMvc.perform(post("/api/v1/businesses/" + shopB + "/sales")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqB)))
                .andExpect(status().isForbidden());

        Product productA = new Product();
        productA.setBusinessId(shopA);
        productA.setName("Item A");
        productA.setCategory("General");
        productA.setSellingPrice(new BigDecimal("400.00"));
        productA = productRepository.save(productA);

        CompleteSaleRequest reqA = new CompleteSaleRequest();
        reqA.setPaymentMethod("MPESA");
        reqA.setMpesaReceiptCode("SHARED_CODE_888");
        SaleItemRequest itemA = new SaleItemRequest();
        itemA.setProductId(productA.getId());
        itemA.setQuantity(new BigDecimal("1.00"));
        itemA.setUnit("UNIT");
        reqA.setItems(List.of(itemA));

        mockMvc.perform(post("/api/v1/businesses/" + shopA + "/sales")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    @Test
    void test8_DuplicateTransIdCreatesOneRecord() throws Exception {
        Map<String, Object> payload = Map.of(
                "TransID", "DUP_TRANS_123",
                "TransAmount", "100.00",
                "BusinessShortCode", "174379",
                "MSISDN", "254755555555"
        );
        mockMvc.perform(post("/api/v1/payments/c2b/" + secret + "/confirmation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/payments/c2b/" + secret + "/confirmation")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk());

        long count = mpesaTransactionRepository.findAll().stream()
                .filter(t -> "DUP_TRANS_123".equals(t.getMpesaReceiptNumber()))
                .count();
        assertEquals(1, count);
    }

    private void confirm(String transId, String shortCode) throws Exception {
        mockMvc.perform(post("/api/v1/payments/c2b/" + secret + "/confirmation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "TransID", transId, "TransAmount", "100.00",
                                "BusinessShortCode", shortCode, "MSISDN", "254700000000"))))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions sell(UUID shop, String code) throws Exception {
        Product p = new Product();
        p.setBusinessId(shop);
        p.setName("Item");
        p.setCategory("General");
        p.setSellingPrice(new BigDecimal("100.00"));
        p = productRepository.save(p);

        SaleItemRequest item = new SaleItemRequest();
        item.setProductId(p.getId());
        item.setQuantity(BigDecimal.ONE);
        item.setUnit("UNIT");

        CompleteSaleRequest req = new CompleteSaleRequest();
        req.setPaymentMethod("MPESA");
        req.setMpesaReceiptCode(code);
        req.setItems(List.of(item));

        return mockMvc.perform(post("/api/v1/businesses/" + shop + "/sales")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));
    }

    @Test
    void codeTypedByShopBBeforeCallbackStillGoesToShopA() throws Exception {
        UUID shopA = createActiveShop("Shop A", "174379", "300100");
        UUID shopB = createActiveShop("Shop B", "174380", "300200");

        sell(shopB, "EARLY777").andExpect(status().isCreated());
        confirm("EARLY777", "174379");
        sell(shopA, "EARLY777").andExpect(status().isCreated());

        MpesaTransaction tx = mpesaTransactionRepository.findByMpesaReceiptNumber("EARLY777").orElseThrow();
        assertEquals(shopA, tx.getBusinessId());
        assertEquals("MATCHED", tx.getStatus());
    }

    @Test
    void unroutedPaymentCannotBeClaimed() throws Exception {
        UUID shop = createActiveShop("Shop B", "174380", "300200");
        confirm("NOSHOP1", "999999");
        sell(shop, "NOSHOP1").andExpect(status().isForbidden());
    }

    @Test
    void pendingShopReceivesNothing() throws Exception {
        UUID shop = createActiveShop("Shop A", "174379", "300100");
        Business b = businessRepository.findById(shop).orElseThrow();
        b.setMpesaC2bStatus("PENDING_APPROVAL");
        businessRepository.save(b);

        confirm("PEND1", "174379");
        assertNull(mpesaTransactionRepository.findByMpesaReceiptNumber("PEND1").orElseThrow().getBusinessId());
    }
}
