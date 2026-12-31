package com.example.dukapos.service;

import com.example.dukapos.dto.AnalyticsDtos.*;
import com.example.dukapos.model.BusinessMembership;
import com.example.dukapos.model.Product;
import com.example.dukapos.model.Sale;
import com.example.dukapos.model.SaleItem;
import com.example.dukapos.repository.ProductRepository;
import com.example.dukapos.repository.SaleRepository;
import com.example.dukapos.security.MembershipGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AnalyticsService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final MembershipGuard membershipGuard;

    public AnalyticsService(SaleRepository saleRepository,
                             ProductRepository productRepository,
                             MembershipGuard membershipGuard) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.membershipGuard = membershipGuard;
    }

    public Instant getCutoff(int days) {
        ZoneId nairobiZone = ZoneId.of("Africa/Nairobi");
        ZonedDateTime nowNairobi = ZonedDateTime.now(nairobiZone);
        if (days == 1) {
            return nowNairobi.toLocalDate().atStartOfDay(nairobiZone).toInstant();
        } else if (days == 7) {
            return nowNairobi.minusDays(6).toLocalDate().atStartOfDay(nairobiZone).toInstant();
        }
        return nowNairobi.minusDays(days).toInstant();
    }

    public SalesAnalyticsResponse getSalesAnalytics(UUID businessId, UUID userId, String granularity, int days) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Instant cutoff = getCutoff(days);
        List<Sale> sales = saleRepository.findAll().stream()
                .filter(s -> {
                    if (!s.getBusinessId().equals(businessId)) return false;
                    Instant time = s.getSoldAt() != null ? s.getSoldAt() : s.getCreatedAt();
                    return time != null && (time.isAfter(cutoff) || time.equals(cutoff));
                })
                .collect(Collectors.toList());

        BigDecimal totalRevenue = sales.stream()
                .map(s -> s.getTotalAmount() != null ? s.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalProfit = sales.stream()
                .map(s -> s.getGrossProfit() != null ? s.getGrossProfit() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal overallMargin = totalRevenue.compareTo(BigDecimal.ZERO) > 0 ? totalProfit.divide(totalRevenue, 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100")).setScale(1, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        List<SalesSeriesPoint> points = new ArrayList<>();
        points.add(new SalesSeriesPoint(
                days == 1 ? "Today" : ("Last " + days + " Days"),
                cutoff,
                Instant.now(),
                sales.size(),
                totalRevenue,
                isOwner ? totalProfit : null,
                isOwner ? overallMargin : null
        ));

        return new SalesAnalyticsResponse(
                points,
                sales.size(),
                totalRevenue,
                isOwner ? totalProfit : null,
                isOwner ? overallMargin : null
        );
    }

    public ProductAnalyticsResponse getProductAnalytics(UUID businessId, UUID userId, int days, int limit) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Instant cutoff = getCutoff(days);
        List<Sale> sales = saleRepository.findAll().stream()
                .filter(s -> {
                    if (!s.getBusinessId().equals(businessId)) return false;
                    Instant time = s.getSoldAt() != null ? s.getSoldAt() : s.getCreatedAt();
                    return time != null && (time.isAfter(cutoff) || time.equals(cutoff));
                })
                .collect(Collectors.toList());

        Map<UUID, ProductPerformanceItemMap> map = new HashMap<>();
        for (Sale s : sales) {
            if (s.getItems() == null) continue;
            for (SaleItem item : s.getItems()) {
                ProductPerformanceItemMap agg = map.computeIfAbsent(item.getProductId(), k -> {
                    Product p = productRepository.findById(k).orElse(null);
                    String name = p != null ? p.getName() : (item.getProductNameSnapshot() != null ? item.getProductNameSnapshot() : "Product");
                    String cat = p != null ? p.getCategory() : "General";
                    return new ProductPerformanceItemMap(item.getProductId(), name, cat);
                });
                BigDecimal baseQty = item.getBaseQuantity() != null ? item.getBaseQuantity() : BigDecimal.ZERO;
                BigDecimal lineTot = item.getLineTotal() != null ? item.getLineTotal() : BigDecimal.ZERO;
                agg.quantitySold = agg.quantitySold.add(baseQty);
                agg.revenue = agg.revenue.add(lineTot);
                if (item.getLineProfit() != null) {
                    agg.profit = agg.profit.add(item.getLineProfit());
                }
            }
        }

        List<ProductPerformanceItem> items = map.values().stream().map(m -> {
            BigDecimal margin = m.revenue.compareTo(BigDecimal.ZERO) > 0 ? m.profit.divide(m.revenue, 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100")).setScale(1, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
            return new ProductPerformanceItem(
                    m.productId,
                    m.productName,
                    m.category,
                    m.quantitySold,
                    m.revenue,
                    isOwner ? m.profit : null,
                    isOwner ? margin : null
            );
        }).collect(Collectors.toList());

        List<ProductPerformanceItem> bestSelling = items.stream().sorted(Comparator.comparing(ProductPerformanceItem::getQuantitySold).reversed()).limit(limit).collect(Collectors.toList());
        List<ProductPerformanceItem> topRevenue = items.stream().sorted(Comparator.comparing(ProductPerformanceItem::getRevenue).reversed()).limit(limit).collect(Collectors.toList());
        List<ProductPerformanceItem> mostProfitable = isOwner ? items.stream().sorted(Comparator.comparing(ProductPerformanceItem::getTotalProfit, Comparator.nullsLast(Comparator.naturalOrder())).reversed()).limit(limit).collect(Collectors.toList()) : null;
        List<ProductPerformanceItem> slowMoving = items.stream().sorted(Comparator.comparing(ProductPerformanceItem::getQuantitySold)).limit(limit).collect(Collectors.toList());

        return new ProductAnalyticsResponse(bestSelling, slowMoving, topRevenue, mostProfitable);
    }

    public InventoryRecommendationsResponse getInventoryRecommendations(UUID businessId, UUID userId, int lookbackDays, int coverDays) {
        BusinessMembership membership = membershipGuard.verifyMembership(businessId, userId, null);
        boolean isOwner = "OWNER".equals(membership.getRole());

        Instant cutoff = getCutoff(lookbackDays);
        List<Sale> sales = saleRepository.findAll().stream()
                .filter(s -> {
                    if (!s.getBusinessId().equals(businessId)) return false;
                    Instant time = s.getSoldAt() != null ? s.getSoldAt() : s.getCreatedAt();
                    return time != null && (time.isAfter(cutoff) || time.equals(cutoff));
                })
                .collect(Collectors.toList());

        Map<UUID, BigDecimal> salesVol = new HashMap<>();
        for (Sale s : sales) {
            if (s.getItems() == null) continue;
            for (SaleItem item : s.getItems()) {
                BigDecimal qty = item.getBaseQuantity() != null ? item.getBaseQuantity() : BigDecimal.ZERO;
                salesVol.put(item.getProductId(), salesVol.getOrDefault(item.getProductId(), BigDecimal.ZERO).add(qty));
            }
        }

        List<Product> products = productRepository.findAll().stream()
                .filter(p -> p.getBusinessId().equals(businessId) && !p.isArchived())
                .collect(Collectors.toList());

        List<RestockRecommendationItem> recs = new ArrayList<>();
        BigDecimal totalValuation = BigDecimal.ZERO;

        for (Product p : products) {
            BigDecimal stock = p.getCurrentStock() != null ? p.getCurrentStock() : BigDecimal.ZERO;
            BigDecimal minThresh = p.getMinStockThreshold() != null ? p.getMinStockThreshold() : BigDecimal.ZERO;
            BigDecimal vol = salesVol.getOrDefault(p.getId(), BigDecimal.ZERO);
            BigDecimal dailyVelocity = lookbackDays > 0 ? vol.divide(new BigDecimal(lookbackDays), 4, RoundingMode.HALF_UP) : BigDecimal.ZERO;

            BigDecimal daysRemaining = null;
            if (dailyVelocity.compareTo(BigDecimal.ZERO) > 0) {
                daysRemaining = stock.divide(dailyVelocity, 2, RoundingMode.HALF_UP);
            }

            BigDecimal restockQty = BigDecimal.ZERO;
            if (dailyVelocity.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal targetStock = dailyVelocity.multiply(new BigDecimal(coverDays));
                if (stock.compareTo(targetStock) < 0) {
                    restockQty = targetStock.subtract(stock);
                }
            } else if (stock.compareTo(minThresh) <= 0) {
                restockQty = minThresh.multiply(new BigDecimal("2")).subtract(stock);
            }

            String urgency = "HEALTHY";
            String reason = "Stock level is sufficient.";
            if (stock.compareTo(BigDecimal.ZERO) < 0) {
                urgency = "CRITICAL_NEGATIVE";
                reason = "Stock is negative (" + stock + " " + (p.getBaseUnit() != null ? p.getBaseUnit() : "UNIT") + "). Immediate audit & restock required.";
            } else if (stock.compareTo(minThresh) <= 0) {
                urgency = "LOW_OR_SOON";
                reason = "Stock is at or below minimum threshold (" + minThresh + ").";
            } else if (daysRemaining != null && daysRemaining.compareTo(new BigDecimal(coverDays)) <= 0) {
                urgency = "WATCH";
                reason = "Stock projected to deplete in " + daysRemaining + " days based on recent velocity.";
            }

            recs.add(new RestockRecommendationItem(
                    p.getId(),
                    p.getName(),
                    p.getBaseUnit() != null ? p.getBaseUnit() : "UNIT",
                    stock,
                    minThresh,
                    vol,
                    dailyVelocity,
                    daysRemaining,
                    restockQty,
                    urgency,
                    reason
            ));

            if (isOwner) {
                BigDecimal cost = p.getPurchaseCost() != null ? p.getPurchaseCost() : (p.getSellingPrice() != null ? p.getSellingPrice() : BigDecimal.ZERO);
                totalValuation = totalValuation.add(stock.multiply(cost));
            }
        }

        return new InventoryRecommendationsResponse(recs, isOwner ? totalValuation : null);
    }

    private static class ProductPerformanceItemMap {
        UUID productId;
        String productName;
        String category;
        BigDecimal quantitySold = BigDecimal.ZERO;
        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal profit = BigDecimal.ZERO;

        ProductPerformanceItemMap(UUID productId, String productName, String category) {
            this.productId = productId;
            this.productName = productName;
            this.category = category;
        }
    }
}
