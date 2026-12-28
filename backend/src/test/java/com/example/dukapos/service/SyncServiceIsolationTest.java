package com.example.dukapos.service;

import com.example.dukapos.dto.InventoryDtos.*;
import com.example.dukapos.dto.SalesDtos.*;
import com.example.dukapos.dto.SyncDtos.*;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class SyncServiceIsolationTest {

    @Autowired private SyncService syncService;
    @Autowired private InventoryLedgerService inventoryLedgerService;
    @Autowired private PosCheckoutService posCheckoutService;
    @Autowired private BusinessRepository businessRepository;
    @Autowired private BusinessSubscriptionRepository subscriptionRepository;
    @Autowired private BusinessMembershipRepository membershipRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private SaleRepository saleRepository;
    @Autowired private StockMovementRepository stockMovementRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private SyncOperationLogRepository syncLogRepository;
    @Autowired private ObjectMapper objectMapper;

    private UUID ownerUserId;
    private UUID employeeUserId;
    private UUID businessId;
    private Product validProduct;

    @BeforeEach
    void setUp() {
        syncLogRepository.deleteAll();
        stockMovementRepository.deleteAll();
        saleRepository.deleteAll();
        productRepository.deleteAll();
        subscriptionRepository.deleteAll();
        membershipRepository.deleteAll();
        businessRepository.deleteAll();
        userRepository.deleteAll();

        User owner = new User();
        owner.setFullName("Sync Test Owner");
        owner.setEmail("sync_owner@example.com");
        owner.setPasswordHash("hash");
        owner.setEmailVerified(true);
        owner = userRepository.save(owner);
        ownerUserId = owner.getId();

        User employee = new User();
        employee.setFullName("Sync Test Employee");
        employee.setEmail("sync_employee@example.com");
        employee.setPasswordHash("hash");
        employee.setEmailVerified(true);
        employee = userRepository.save(employee);
        employeeUserId = employee.getId();

        Business business = new Business();
        business.setName("Sync Test Shop");
        business.setBusinessType("Duka");
        business.setLocation("Nairobi");
        business.setContactPhone("254700000000");
        business.setCreatedByUserId(ownerUserId);
        business.setBillingExempt(true);
        business = businessRepository.save(business);
        businessId = business.getId();

        BusinessMembership ownerMembership = new BusinessMembership();
        ownerMembership.setBusinessId(businessId);
        ownerMembership.setUserId(ownerUserId);
        ownerMembership.setRole("OWNER");
        ownerMembership.setStatus("ACTIVE");
        membershipRepository.save(ownerMembership);

        BusinessMembership employeeMembership = new BusinessMembership();
        employeeMembership.setBusinessId(businessId);
        employeeMembership.setUserId(employeeUserId);
        employeeMembership.setRole("EMPLOYEE");
        employeeMembership.setStatus("ACTIVE");
        membershipRepository.save(employeeMembership);

        validProduct = new Product();
        validProduct.setBusinessId(businessId);
        validProduct.setName("Valid Bread");
        validProduct.setCategory("General");
        validProduct.setSellingPrice(new BigDecimal("100.00"));
        validProduct.setPurchaseCost(new BigDecimal("60.00"));
        validProduct.setCurrentStock(new BigDecimal("10.00"));
        validProduct = productRepository.save(validProduct);
    }

    private SyncOperationItem createSaleOp(UUID opId, CompleteSaleRequest req) {
        SyncOperationItem op = new SyncOperationItem();
        op.setOperationId(opId);
        op.setOperationType("CREATE_SALE");
        op.setOccurredAt(Instant.now());
        op.setPayload(objectMapper.convertValue(req, Map.class));
        return op;
    }

    private SyncOperationItem createStockMovementOp(UUID opId, CreateMovementRequest req) {
        SyncOperationItem op = new SyncOperationItem();
        op.setOperationId(opId);
        op.setOperationType("RECORD_STOCK_MOVEMENT");
        op.setOccurredAt(Instant.now());
        op.setPayload(objectMapper.convertValue(req, Map.class));
        return op;
    }

    @Test
    void test1_OneRejectedOperationInBatchDoesNotRollbackValidOperation() {
        UUID validOpId = UUID.randomUUID();
        CompleteSaleRequest validReq = new CompleteSaleRequest();
        validReq.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(validProduct.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        validReq.setItems(List.of(itemReq));

        SyncOperationItem validOp = createSaleOp(validOpId, validReq);

        UUID invalidOpId = UUID.randomUUID();
        CompleteSaleRequest invalidReq = new CompleteSaleRequest();
        invalidReq.setPaymentMethod("CASH");
        SaleItemRequest invalidItemReq = new SaleItemRequest();
        invalidItemReq.setProductId(UUID.randomUUID()); // Non-existent product
        invalidItemReq.setQuantity(new BigDecimal("1.00"));
        invalidItemReq.setUnit("UNIT");
        invalidReq.setItems(List.of(invalidItemReq));

        SyncOperationItem invalidOp = createSaleOp(invalidOpId, invalidReq);

        SyncPushRequest pushReq = new SyncPushRequest();
        pushReq.setOperations(List.of(validOp, invalidOp));
        List<SyncOperationResult> results = syncService.pushSync(businessId, ownerUserId, pushReq);

        assertEquals(2, results.size());
        assertEquals("APPLIED", results.get(0).getStatus());
        assertEquals("CONFLICT", results.get(1).getStatus());

        assertEquals(1, saleRepository.findAll().size(), "Valid sale must be saved despite second operation failing");
    }

    @Test
    void test2_ReplayingRejectedOperationReturnsConflictNotDuplicateReplay() {
        UUID opId = UUID.randomUUID();
        CompleteSaleRequest invalidReq = new CompleteSaleRequest();
        invalidReq.setPaymentMethod("CASH");
        SaleItemRequest invalidItemReq = new SaleItemRequest();
        invalidItemReq.setProductId(UUID.randomUUID());
        invalidItemReq.setQuantity(new BigDecimal("1.00"));
        invalidItemReq.setUnit("UNIT");
        invalidReq.setItems(List.of(invalidItemReq));

        SyncOperationItem invalidOp = createSaleOp(opId, invalidReq);

        SyncPushRequest pushReq = new SyncPushRequest();
        pushReq.setOperations(List.of(invalidOp));

        List<SyncOperationResult> results1 = syncService.pushSync(businessId, ownerUserId, pushReq);
        assertEquals("CONFLICT", results1.get(0).getStatus());

        List<SyncOperationResult> results2 = syncService.pushSync(businessId, ownerUserId, pushReq);
        assertEquals("CONFLICT", results2.get(0).getStatus(), "Replaying rejected operation must return CONFLICT, not DUPLICATE_REPLAY");
    }

    @Test
    void test3_EmployeePullSyncReturnsNullForCostAndProfit() {
        CompleteSaleRequest saleReq = new CompleteSaleRequest();
        saleReq.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(validProduct.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        saleReq.setItems(List.of(itemReq));

        posCheckoutService.completeSale(businessId, ownerUserId, saleReq);

        // Employee pulls sync
        SyncPullResponse employeePull = syncService.pullSync(businessId, employeeUserId, Instant.EPOCH, 10);
        assertFalse(employeePull.getSales().isEmpty());

        SaleResponse saleRes = employeePull.getSales().get(0);
        assertNull(saleRes.getTotalCost(), "Employee pull must return null for totalCost");
        assertNull(saleRes.getGrossProfit(), "Employee pull must return null for grossProfit");
        assertNull(saleRes.getItems().get(0).getLineCost(), "Employee pull must return null for lineCost");
        assertNull(saleRes.getItems().get(0).getLineProfit(), "Employee pull must return null for lineProfit");

        // Owner pulls sync
        SyncPullResponse ownerPull = syncService.pullSync(businessId, ownerUserId, Instant.EPOCH, 10);
        SaleResponse ownerSaleRes = ownerPull.getSales().get(0);
        assertNotNull(ownerSaleRes.getTotalCost(), "Owner pull must include totalCost");
        assertNotNull(ownerSaleRes.getGrossProfit(), "Owner pull must include grossProfit");
    }

    @Test
    void test4_DuplicateStockMovementWithSameOpIdDoesNotDeductStockTwice() {
        UUID opId = UUID.randomUUID();
        CreateMovementRequest movReq = new CreateMovementRequest();
        movReq.setProductId(validProduct.getId());
        movReq.setMovementType("STOCK_IN");
        movReq.setQuantity(new BigDecimal("5.00"));
        movReq.setUnit("UNIT");
        movReq.setClientOperationId(opId);

        SyncOperationItem stockOp = createStockMovementOp(opId, movReq);

        // First push
        List<SyncOperationResult> res1 = syncService.pushSync(businessId, ownerUserId, new SyncPushRequest() {{ setOperations(List.of(stockOp)); }});
        assertEquals("APPLIED", res1.get(0).getStatus());

        Product pAfterFirst = productRepository.findById(validProduct.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("15.00").compareTo(pAfterFirst.getCurrentStock()), "Stock should be 10 + 5 = 15");

        // Resend same movement request
        inventoryLedgerService.recordMovement(businessId, ownerUserId, movReq);

        Product pAfterSecond = productRepository.findById(validProduct.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("15.00").compareTo(pAfterSecond.getCurrentStock()), "Stock must NOT increase a second time for duplicate clientOperationId");
    }

    @Test
    void test5_TemporaryFailureSavesNoLogAndSucceedsWhenSentAgain() {
        Business tempBusiness = new Business();
        tempBusiness.setName("Temp Failure Shop");
        tempBusiness.setBusinessType("Duka");
        tempBusiness.setLocation("Nairobi");
        tempBusiness.setContactPhone("254700000000");
        tempBusiness.setCreatedByUserId(ownerUserId);
        tempBusiness.setBillingExempt(false);
        tempBusiness = businessRepository.save(tempBusiness);

        BusinessMembership tempMem = new BusinessMembership();
        tempMem.setBusinessId(tempBusiness.getId());
        tempMem.setUserId(ownerUserId);
        tempMem.setRole("OWNER");
        tempMem.setStatus("ACTIVE");
        membershipRepository.save(tempMem);

        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(tempBusiness.getId());
        sub.setPlanCode("STANDARD_MONTHLY");
        sub.setStatus("EXPIRED");
        subscriptionRepository.save(sub);

        Product tempProduct = new Product();
        tempProduct.setBusinessId(tempBusiness.getId());
        tempProduct.setName("Temp Product");
        tempProduct.setCategory("General");
        tempProduct.setSellingPrice(new BigDecimal("100.00"));
        tempProduct.setCurrentStock(new BigDecimal("10.00"));
        tempProduct = productRepository.save(tempProduct);

        UUID opId = UUID.randomUUID();
        CompleteSaleRequest saleReq = new CompleteSaleRequest();
        saleReq.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(tempProduct.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        saleReq.setItems(List.of(itemReq));

        SyncOperationItem saleOp = createSaleOp(opId, saleReq);

        // First attempt -> fails with 402 (temporary paywall error)
        List<SyncOperationResult> res1 = syncService.pushSync(tempBusiness.getId(), ownerUserId, new SyncPushRequest() {{ setOperations(List.of(saleOp)); }});
        assertEquals("RETRY_TEMPORARY_ERROR", res1.get(0).getStatus());
        assertTrue(syncLogRepository.findByClientOperationId(opId).isEmpty(), "No log must be saved for temporary failure");

        // Now fix the shop to billing exempt (simulating subscription payment / temporary fix)
        tempBusiness.setBillingExempt(true);
        businessRepository.save(tempBusiness);

        final UUID tempBizId = tempBusiness.getId();
        // Resend same operation
        List<SyncOperationResult> res2 = syncService.pushSync(tempBizId, ownerUserId, new SyncPushRequest() {{ setOperations(List.of(saleOp)); }});
        assertEquals("APPLIED", res2.get(0).getStatus());
        assertEquals(1, saleRepository.findAll().stream().filter(s -> s.getBusinessId().equals(tempBizId)).count(), "Sale must be saved on resend");
    }

    @Test
    void test6_PaymentRequired402ErrorIsRetryableAndSavesNoLog() {
        Business subBusiness = new Business();
        subBusiness.setName("Paywall Test Shop");
        subBusiness.setBusinessType("Duka");
        subBusiness.setLocation("Nairobi");
        subBusiness.setContactPhone("254700000000");
        subBusiness.setCreatedByUserId(ownerUserId);
        subBusiness.setBillingExempt(false);
        subBusiness = businessRepository.save(subBusiness);

        BusinessMembership subMem = new BusinessMembership();
        subMem.setBusinessId(subBusiness.getId());
        subMem.setUserId(ownerUserId);
        subMem.setRole("OWNER");
        subMem.setStatus("ACTIVE");
        membershipRepository.save(subMem);

        BusinessSubscription sub = new BusinessSubscription();
        sub.setBusinessId(subBusiness.getId());
        sub.setPlanCode("STANDARD_MONTHLY");
        sub.setStatus("EXPIRED");
        subscriptionRepository.save(sub);

        Product subProduct = new Product();
        subProduct.setBusinessId(subBusiness.getId());
        subProduct.setName("Sub Bread");
        subProduct.setCategory("General");
        subProduct.setSellingPrice(new BigDecimal("100.00"));
        subProduct.setCurrentStock(new BigDecimal("10.00"));
        subProduct = productRepository.save(subProduct);

        UUID opId = UUID.randomUUID();
        CompleteSaleRequest saleReq = new CompleteSaleRequest();
        saleReq.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(subProduct.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        saleReq.setItems(List.of(itemReq));

        SyncOperationItem saleOp = createSaleOp(opId, saleReq);
        List<SyncOperationResult> res = syncService.pushSync(subBusiness.getId(), ownerUserId, new SyncPushRequest() {{ setOperations(List.of(saleOp)); }});

        assertEquals("RETRY_TEMPORARY_ERROR", res.get(0).getStatus(), "402 Payment Required must return RETRY_TEMPORARY_ERROR");
        assertTrue(syncLogRepository.findByClientOperationId(opId).isEmpty(), "No log must be saved for 402 paywall error");
    }
}
