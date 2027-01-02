package com.example.dukapos.service;

import com.example.dukapos.dto.InventoryDtos.*;
import com.example.dukapos.dto.ProductDtos;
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
import org.springframework.web.server.ResponseStatusException;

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
    @Autowired private ProductService productService;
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

    @Test
    void test7_SuppliedProductIdIsSavedUnchanged() {
        UUID predefinedId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();

        ProductDtos.CreateProductRequest req = new ProductDtos.CreateProductRequest();
        req.setId(predefinedId);
        req.setName("Predefined Product");
        req.setCategory("General");
        req.setSellingPrice(new BigDecimal("150.00"));
        req.setInitialStock(new BigDecimal("20.00"));

        SyncOperationItem op = new SyncOperationItem();
        op.setOperationId(opId);
        op.setOperationType("CREATE_PRODUCT");
        op.setOccurredAt(Instant.now());
        op.setPayload(objectMapper.convertValue(req, Map.class));

        SyncPushRequest pushReq = new SyncPushRequest();
        pushReq.setOperations(List.of(op));

        List<SyncOperationResult> results = syncService.pushSync(businessId, ownerUserId, pushReq);
        assertEquals("APPLIED", results.get(0).getStatus());

        Product p = productRepository.findById(predefinedId).orElse(null);
        assertNotNull(p, "Product must be saved with the pre-assigned client UUID");
        assertEquals(predefinedId, p.getId());
    }

    @Test
    void test8_ReprocessCreateProductUnknownOperationConflict() {
        UUID opId = UUID.randomUUID();

        SyncOperationLog oldLog = new SyncOperationLog();
        oldLog.setBusinessId(businessId);
        oldLog.setClientOperationId(opId);
        oldLog.setOperationType("CREATE_PRODUCT");
        oldLog.setActorUserId(ownerUserId);
        oldLog.setStatus("CONFLICT");
        oldLog.setDetailMessage("Unknown operation type: CREATE_PRODUCT");
        syncLogRepository.save(oldLog);

        ProductDtos.CreateProductRequest req = new ProductDtos.CreateProductRequest();
        req.setName("Reprocessed Product");
        req.setCategory("General");
        req.setSellingPrice(new BigDecimal("200.00"));

        SyncOperationItem op = new SyncOperationItem();
        op.setOperationId(opId);
        op.setOperationType("CREATE_PRODUCT");
        op.setOccurredAt(Instant.now());
        op.setPayload(objectMapper.convertValue(req, Map.class));

        SyncPushRequest pushReq = new SyncPushRequest();
        pushReq.setOperations(List.of(op));

        List<SyncOperationResult> results = syncService.pushSync(businessId, ownerUserId, pushReq);
        assertEquals("APPLIED", results.get(0).getStatus(), "Previous Unknown operation type CONFLICT must be reprocessed successfully");

        SyncOperationLog updatedLog = syncLogRepository.findByClientOperationId(opId).orElseThrow();
        assertEquals("APPLIED", updatedLog.getStatus());
    }

    @Test
    void test9_OtherOldConflictIsNotReprocessed() {
        UUID opId = UUID.randomUUID();

        SyncOperationLog oldLog = new SyncOperationLog();
        oldLog.setBusinessId(businessId);
        oldLog.setClientOperationId(opId);
        oldLog.setOperationType("CREATE_SALE");
        oldLog.setActorUserId(ownerUserId);
        oldLog.setStatus("CONFLICT");
        oldLog.setDetailMessage("Cart discount cannot exceed subtotal");
        syncLogRepository.save(oldLog);

        CompleteSaleRequest req = new CompleteSaleRequest();
        req.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(validProduct.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        req.setItems(List.of(itemReq));

        SyncOperationItem op = createSaleOp(opId, req);

        List<SyncOperationResult> results = syncService.pushSync(businessId, ownerUserId, new SyncPushRequest() {{ setOperations(List.of(op)); }});
        assertEquals("CONFLICT", results.get(0).getStatus(), "Other old conflicts must NOT be reprocessed");
        assertEquals("Cart discount cannot exceed subtotal", results.get(0).getMessage());
    }

    @Test
    void test10_CreateProductDuplicateIdSameBusinessReturnsExisting() {
        UUID predefinedId = UUID.randomUUID();

        ProductDtos.CreateProductRequest req1 = new ProductDtos.CreateProductRequest();
        req1.setId(predefinedId);
        req1.setName("Product One");
        req1.setCategory("General");
        req1.setSellingPrice(new BigDecimal("100.00"));
        req1.setInitialStock(new BigDecimal("10.00"));

        ProductDtos.ProductResponse res1 = productService.createProduct(businessId, ownerUserId, req1);
        assertEquals(predefinedId, res1.getId());
        assertEquals("Product One", res1.getName());

        // Call again with same ID
        ProductDtos.CreateProductRequest req2 = new ProductDtos.CreateProductRequest();
        req2.setId(predefinedId);
        req2.setName("Product One Modified");
        req2.setCategory("General");
        req2.setSellingPrice(new BigDecimal("200.00"));
        req2.setInitialStock(new BigDecimal("50.00"));

        ProductDtos.ProductResponse res2 = productService.createProduct(businessId, ownerUserId, req2);
        assertEquals(predefinedId, res2.getId());
        assertEquals("Product One", res2.getName(), "Existing product must be returned unchanged");
    }

    @Test
    void test11_CreateProductDuplicateIdDifferentBusinessThrowsForbidden() {
        Business business2 = new Business();
        business2.setName("Second Shop");
        business2.setBusinessType("Duka");
        business2.setLocation("Nairobi");
        business2.setContactPhone("254700000001");
        business2.setCreatedByUserId(ownerUserId);
        business2.setBillingExempt(true);
        business2 = businessRepository.save(business2);

        BusinessMembership mem2 = new BusinessMembership();
        mem2.setBusinessId(business2.getId());
        mem2.setUserId(ownerUserId);
        mem2.setRole("OWNER");
        mem2.setStatus("ACTIVE");
        membershipRepository.save(mem2);

        UUID predefinedId = UUID.randomUUID();

        ProductDtos.CreateProductRequest req1 = new ProductDtos.CreateProductRequest();
        req1.setId(predefinedId);
        req1.setName("Shop 1 Product");
        req1.setCategory("General");
        req1.setSellingPrice(new BigDecimal("100.00"));

        productService.createProduct(businessId, ownerUserId, req1);

        // Attempt to create in shop 2 using shop 1's product ID
        ProductDtos.CreateProductRequest req2 = new ProductDtos.CreateProductRequest();
        req2.setId(predefinedId);
        req2.setName("Shop 2 Product");
        req2.setCategory("General");
        req2.setSellingPrice(new BigDecimal("100.00"));

        final UUID shop2Id = business2.getId();
        assertThrows(ResponseStatusException.class, () -> {
            productService.createProduct(shop2Id, ownerUserId, req2);
        });
    }

    @Test
    void test12_OnlineSaleRetriedViaQueueCreatesOneRecordAndChangesStockOnce() {
        UUID opId = UUID.randomUUID();
        UUID saleId = UUID.randomUUID();

        CompleteSaleRequest saleReq = new CompleteSaleRequest();
        saleReq.setId(saleId);
        saleReq.setClientOperationId(opId);
        saleReq.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(validProduct.getId());
        itemReq.setQuantity(new BigDecimal("2.00"));
        itemReq.setUnit("UNIT");
        saleReq.setItems(List.of(itemReq));

        // Online sale completed
        SaleResponse res1 = posCheckoutService.completeSale(businessId, ownerUserId, saleReq);
        assertEquals(saleId, res1.getId());

        BigDecimal stockAfterOnline = productRepository.findById(validProduct.getId()).orElseThrow().getCurrentStock();
        assertEquals(0, new BigDecimal("8.00").compareTo(stockAfterOnline), "Stock should be 10 - 2 = 8");

        // Retried online request through sync queue using same opId & saleId
        SyncOperationItem saleOp = createSaleOp(opId, saleReq);
        List<SyncOperationResult> syncResults = syncService.pushSync(businessId, ownerUserId, new SyncPushRequest() {{ setOperations(List.of(saleOp)); }});

        assertTrue("APPLIED".equals(syncResults.get(0).getStatus()) || "DUPLICATE_REPLAY".equals(syncResults.get(0).getStatus()));

        BigDecimal stockAfterRetry = productRepository.findById(validProduct.getId()).orElseThrow().getCurrentStock();
        assertEquals(0, new BigDecimal("8.00").compareTo(stockAfterRetry), "Stock must NOT change on retry");
        assertEquals(1, saleRepository.findAll().size(), "Only one sale record must exist in DB");
    }

    @Test
    void test13_SuppliedSaleIdIsSavedUnchangedAndRetryDoesNotDuplicate() {
        UUID predefinedSaleId = UUID.randomUUID();
        UUID clientOpId = UUID.randomUUID();

        CompleteSaleRequest saleReq = new CompleteSaleRequest();
        saleReq.setId(predefinedSaleId);
        saleReq.setClientOperationId(clientOpId);
        saleReq.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(validProduct.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        saleReq.setItems(List.of(itemReq));

        SaleResponse response = posCheckoutService.completeSale(businessId, ownerUserId, saleReq);
        assertEquals(predefinedSaleId, response.getId());

        Sale savedSale = saleRepository.findById(predefinedSaleId).orElse(null);
        assertNotNull(savedSale, "Sale must be saved with the pre-assigned client UUID");
        assertEquals(predefinedSaleId, savedSale.getId());

        // Retry same sale request
        SaleResponse retryResponse = posCheckoutService.completeSale(businessId, ownerUserId, saleReq);
        assertEquals(predefinedSaleId, retryResponse.getId());
        assertEquals(1, saleRepository.findAll().size(), "Retry must not duplicate sale record");
    }

    @Test
    void test14_ConflictLogPlusExistingSaleReturnsDuplicateReplayAndRepairsLogToApplied() {
        UUID opId = UUID.randomUUID();
        UUID saleId = UUID.randomUUID();

        CompleteSaleRequest saleReq = new CompleteSaleRequest();
        saleReq.setId(saleId);
        saleReq.setClientOperationId(opId);
        saleReq.setPaymentMethod("CASH");
        SaleItemRequest itemReq = new SaleItemRequest();
        itemReq.setProductId(validProduct.getId());
        itemReq.setQuantity(new BigDecimal("1.00"));
        itemReq.setUnit("UNIT");
        saleReq.setItems(List.of(itemReq));

        posCheckoutService.completeSale(businessId, ownerUserId, saleReq);

        SyncOperationLog conflictLog = new SyncOperationLog();
        conflictLog.setBusinessId(businessId);
        conflictLog.setClientOperationId(opId);
        conflictLog.setOperationType("CREATE_SALE");
        conflictLog.setActorUserId(ownerUserId);
        conflictLog.setStatus("CONFLICT");
        conflictLog.setDetailMessage("This M-Pesa code is already on a receipt.");
        syncLogRepository.save(conflictLog);

        SyncOperationItem saleOp = createSaleOp(opId, saleReq);
        List<SyncOperationResult> results = syncService.pushSync(businessId, ownerUserId, new SyncPushRequest() {{ setOperations(List.of(saleOp)); }});

        assertEquals("DUPLICATE_REPLAY", results.get(0).getStatus(), "Existing sale must return DUPLICATE_REPLAY");

        SyncOperationLog repairedLog = syncLogRepository.findByClientOperationId(opId).orElseThrow();
        assertEquals("APPLIED", repairedLog.getStatus(), "Log status must be repaired to APPLIED");
        assertEquals(1, saleRepository.findAll().size(), "No second sale must be created");

        BigDecimal currentStock = productRepository.findById(validProduct.getId()).orElseThrow().getCurrentStock();
        assertEquals(0, new BigDecimal("9.00").compareTo(currentStock), "Stock must NOT change a second time");
    }
}
