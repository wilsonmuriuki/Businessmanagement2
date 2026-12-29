package com.example.dukapos.service;

import com.example.dukapos.dto.DashboardDto;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.Product;
import com.example.dukapos.model.ReceiptTender;
import com.example.dukapos.model.Sale;
import com.example.dukapos.repository.ProductRepository;
import com.example.dukapos.repository.SaleRepository;
import com.example.dukapos.security.MembershipGuard;
import com.example.dukapos.security.SubscriptionAccessGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final MembershipGuard membershipGuard;
    private final SubscriptionAccessGuard subscriptionAccessGuard;
    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;

    public DashboardService(MembershipGuard membershipGuard,
                            SubscriptionAccessGuard subscriptionAccessGuard,
                            SaleRepository saleRepository,
                            ProductRepository productRepository) {
        this.membershipGuard = membershipGuard;
        this.subscriptionAccessGuard = subscriptionAccessGuard;
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public DashboardDto getDashboard(UUID businessId, UUID userId) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        subscriptionAccessGuard.verifyReadAccess(businessId);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Instant weekAgo = Instant.now().minus(7, ChronoUnit.DAYS);

        List<Sale> allSales = saleRepository.findAll().stream()
                .filter(s -> s.getBusinessId().equals(businessId))
                .collect(Collectors.toList());

        List<Sale> weeklySales = allSales.stream()
                .filter(s -> {
                    Instant time = s.getSoldAt() != null ? s.getSoldAt() : s.getCreatedAt();
                    return time != null && time.isAfter(weekAgo);
                })
                .collect(Collectors.toList());

        long weeklySalesCount = weeklySales.size();
        BigDecimal weeklyRevenue = weeklySales.stream()
                .map(s -> s.getTotalAmount() != null ? s.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal weeklyGrossProfit = null;
        if (isOwner) {
            weeklyGrossProfit = weeklySales.stream()
                    .map(s -> s.getGrossProfit() != null ? s.getGrossProfit() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        List<Product> products = productRepository.findAll().stream()
                .filter(p -> p.getBusinessId().equals(businessId) && !p.isArchived())
                .collect(Collectors.toList());

        BigDecimal inventoryValuation = null;
        if (isOwner) {
            inventoryValuation = products.stream()
                    .map(p -> {
                        BigDecimal stock = p.getCurrentStock() != null ? p.getCurrentStock() : BigDecimal.ZERO;
                        BigDecimal cost = p.getPurchaseCost() != null ? p.getPurchaseCost() : BigDecimal.ZERO;
                        return stock.multiply(cost);
                    })
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        List<String> lowStockAlerts = products.stream()
                .filter(p -> {
                    BigDecimal stock = p.getCurrentStock() != null ? p.getCurrentStock() : BigDecimal.ZERO;
                    BigDecimal thresh = p.getMinStockThreshold() != null ? p.getMinStockThreshold() : BigDecimal.ZERO;
                    return stock.compareTo(thresh) <= 0;
                })
                .map(p -> "Low Stock Alert: " + p.getName() + " (" + (p.getCurrentStock() != null ? p.getCurrentStock() : BigDecimal.ZERO) + " " + (p.getBaseUnit() != null ? p.getBaseUnit() : "UNIT") + " remaining)")
                .collect(Collectors.toList());

        List<DashboardDto.TransactionSummaryDto> recentTransactions = allSales.stream()
                .sorted((a, b) -> {
                    Instant aTime = a.getSoldAt() != null ? a.getSoldAt() : (a.getCreatedAt() != null ? a.getCreatedAt() : Instant.EPOCH);
                    Instant bTime = b.getSoldAt() != null ? b.getSoldAt() : (b.getCreatedAt() != null ? b.getCreatedAt() : Instant.EPOCH);
                    return bTime.compareTo(aTime);
                })
                .limit(5)
                .map(s -> {
                    List<String> codes = s.getTenders() != null ? s.getTenders().stream()
                            .map(ReceiptTender::getMpesaReceiptCode)
                            .filter(c -> c != null && !c.isBlank())
                            .distinct()
                            .collect(Collectors.toList()) : Collections.emptyList();
                    return new DashboardDto.TransactionSummaryDto(
                            s.getId().toString(),
                            s.getReceiptNumber() != null ? s.getReceiptNumber() : "RCP-0000",
                            s.getTotalAmount() != null ? s.getTotalAmount() : BigDecimal.ZERO,
                            s.getSoldAt() != null ? s.getSoldAt().toString() : (s.getCreatedAt() != null ? s.getCreatedAt().toString() : Instant.now().toString()),
                            codes
                    );
                })
                .collect(Collectors.toList());

        return new DashboardDto(
                weeklySalesCount,
                weeklyRevenue,
                weeklyGrossProfit,
                inventoryValuation,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                recentTransactions,
                lowStockAlerts.isEmpty() ? Collections.singletonList("System operating normally. Start adding products or recording sales!") : lowStockAlerts
        );
    }
}
