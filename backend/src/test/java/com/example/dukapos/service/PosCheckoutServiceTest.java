package com.example.dukapos.service;

import com.example.dukapos.dto.DashboardDto;
import com.example.dukapos.dto.SalesDtos.*;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class PosCheckoutServiceTest {

    @Autowired private PosCheckoutService posCheckoutService;
    @Autowired private DashboardService dashboardService;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessMembershipRepository membershipRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SaleRepository saleRepository;
    @Autowired private SaleItemRepository saleItemRepository;
    @Autowired private StockMovementRepository stockMovementRepository;

    private UUID userId;
    private UUID businessId;
    private UUID productId;

    @BeforeEach
    void setUp() {
        saleItemRepository.deleteAll();
        stockMovementRepository.deleteAll();
        saleRepository.deleteAll();
        productRepository.deleteAll();
        membershipRepository.deleteAll();
        subscriptionRepository.deleteAll();
        businessRepository.deleteAll();
        tokenRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User();
        user.setFullName("Test User");
        user.setEmail("test@example.com");
        user.setPasswordHash("hashedpassword");
        user.setEmailVerified(true);
        user = userRepository.save(user);
        userId = user.getId();

        Business business = new Business();
        business.setName("Test Duka");
        business.setBusinessType("Duka");
        business.setLocation("Nairobi");
        business.setContactPhone("254700000000");
        business.setCurrencyCode("KES");
        business.setCreatedByUserId(userId);
        business = businessRepository.save(business);
        businessId = business.getId();

        BusinessMembership membership = new BusinessMembership();
        membership.setBusinessId(businessId);
        membership.setUserId(userId);
        membership.setRole("OWNER");
        membership.setStatus("ACTIVE");
        membershipRepository.save(membership);

        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(businessId);
        sub.setPlanCode("STANDARD_MONTHLY");
        sub.setStatus("ACTIVE");
        sub.setMonthlyAmount(new BigDecimal("300.00"));
        sub.setCurrencyCode("KES");
        sub.setCurrentPeriodStart(Instant.now());
        sub.setCurrentPeriodEnd(Instant.now().plus(30, ChronoUnit.DAYS));
        subscriptionRepository.save(sub);

        Product product = new Product();
        product.setBusinessId(businessId);
        product.setName("Sugar 1KG");
        product.setCategory("Grains & Flour");
        product.setBaseUnit("KG");
        product.setSellingPrice(new BigDecimal("100.00"));
        product.setPurchaseCost(new BigDecimal("80.00"));
        product.setCurrentStock(new BigDecimal("20.000"));
        product.setMinStockThreshold(new BigDecimal("5.000"));
        product = productRepository.save(product);
        productId = product.getId();
    }

    @Test
    void testFractionalQuantitySale1Point5And0Point25Kg() {
        // Sell 1.5 kg
        SaleItemRequest item1 = new SaleItemRequest();
        item1.setProductId(productId);
        item1.setQuantity(new BigDecimal("1.500"));
        item1.setUnit("KG");

        CompleteSaleRequest req1 = new CompleteSaleRequest();
        req1.setItems(List.of(item1));
        req1.setPaymentMethod("CASH");
        req1.setClientOperationId(UUID.randomUUID());

        SaleResponse res1 = posCheckoutService.completeSale(businessId, userId, req1);
        assertEquals(0, new BigDecimal("150.00").compareTo(res1.getTotalAmount()));

        // Sell 0.25 kg
        SaleItemRequest item2 = new SaleItemRequest();
        item2.setProductId(productId);
        item2.setQuantity(new BigDecimal("0.250"));
        item2.setUnit("KG");

        CompleteSaleRequest req2 = new CompleteSaleRequest();
        req2.setItems(List.of(item2));
        req2.setPaymentMethod("CASH");
        req2.setClientOperationId(UUID.randomUUID());

        SaleResponse res2 = posCheckoutService.completeSale(businessId, userId, req2);
        assertEquals(0, new BigDecimal("25.00").compareTo(res2.getTotalAmount()));

        // Verify product stock deducted = 1.75 kg (20.000 - 1.750 = 18.250)
        Product updatedProduct = productRepository.findById(productId).orElseThrow();
        assertEquals(0, new BigDecimal("18.250").compareTo(updatedProduct.getCurrentStock()));

        // Verify movements
        List<StockMovement> movements = stockMovementRepository.findAll();
        assertEquals(2, movements.size());

        // Verify Dashboard revenue = 175.00, gross profit = (100 - 80) * 1.75 = 35.00
        DashboardDto dashboard = dashboardService.getDashboard(businessId, userId);
        assertEquals(2, dashboard.getWeeklySalesCount());
        assertEquals(0, new BigDecimal("175.00").compareTo(dashboard.getWeeklyRevenue()));
        assertEquals(0, new BigDecimal("35.00").compareTo(dashboard.getWeeklyGrossProfit()));
    }

    @Test
    void testSellSmallerUnitGramsForKgProduct() {
        // Sell 500 g of product stocked in KG
        SaleItemRequest item = new SaleItemRequest();
        item.setProductId(productId);
        item.setQuantity(new BigDecimal("500.000"));
        item.setUnit("G");

        CompleteSaleRequest req = new CompleteSaleRequest();
        req.setItems(List.of(item));
        req.setPaymentMethod("CASH");
        req.setClientOperationId(UUID.randomUUID());

        SaleResponse res = posCheckoutService.completeSale(businessId, userId, req);
        assertEquals(0, new BigDecimal("50.00").compareTo(res.getTotalAmount()));

        // Assert 0.500 kg deducted (20.000 - 0.500 = 19.500)
        Product updatedProduct = productRepository.findById(productId).orElseThrow();
        assertEquals(0, new BigDecimal("19.500").compareTo(updatedProduct.getCurrentStock()));
    }

    @Test
    void testMoneyRoundingRuleForFractionalPrice() {
        // Price KSh 33.33/kg x 0.25 kg = 8.3325 -> rounded to KSh 8.33
        Product p33 = new Product();
        p33.setBusinessId(businessId);
        p33.setName("Bulk Beans");
        p33.setCategory("Grains");
        p33.setBaseUnit("KG");
        p33.setSellingPrice(new BigDecimal("33.33"));
        p33.setPurchaseCost(new BigDecimal("20.00"));
        p33.setCurrentStock(new BigDecimal("50.000"));
        p33.setMinStockThreshold(new BigDecimal("5.000"));
        p33 = productRepository.save(p33);

        SaleItemRequest item = new SaleItemRequest();
        item.setProductId(p33.getId());
        item.setQuantity(new BigDecimal("0.250"));
        item.setUnit("KG");

        CompleteSaleRequest req = new CompleteSaleRequest();
        req.setItems(List.of(item));
        req.setPaymentMethod("CASH");
        req.setClientOperationId(UUID.randomUUID());

        SaleResponse res = posCheckoutService.completeSale(businessId, userId, req);
        assertEquals(0, new BigDecimal("8.33").compareTo(res.getTotalAmount()));
    }

    @Test
    void testRepeatedGramSalesNoStockDrift() {
        // Sell 100 g (0.1 kg) repeatedly 5 times = 0.5 kg total
        for (int i = 0; i < 5; i++) {
            SaleItemRequest item = new SaleItemRequest();
            item.setProductId(productId);
            item.setQuantity(new BigDecimal("100.000"));
            item.setUnit("G");

            CompleteSaleRequest req = new CompleteSaleRequest();
            req.setItems(List.of(item));
            req.setClientOperationId(UUID.randomUUID());
            posCheckoutService.completeSale(businessId, userId, req);
        }

        Product updatedProduct = productRepository.findById(productId).orElseThrow();
        assertEquals(0, new BigDecimal("19.500").compareTo(updatedProduct.getCurrentStock()));
    }
}
