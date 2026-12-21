package com.example.dukapos.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "sale_items")
public class SaleItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @Column(name = "business_id", nullable = false)
    private UUID businessId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "product_name_snapshot", nullable = false)
    private String productNameSnapshot;

    @Column(name = "base_unit_snapshot", nullable = false)
    private String baseUnitSnapshot;

    @Column(name = "input_quantity", nullable = false)
    private BigDecimal inputQuantity;

    @Column(name = "input_unit", nullable = false)
    private String inputUnit;

    @Column(name = "base_quantity", nullable = false)
    private BigDecimal baseQuantity;

    @Column(name = "unit_selling_price", nullable = false)
    private BigDecimal unitSellingPrice;

    @Column(name = "unit_purchase_cost")
    private BigDecimal unitPurchaseCost;

    @Column(name = "line_discount", nullable = false)
    private BigDecimal lineDiscount = BigDecimal.ZERO;

    @Column(name = "line_total", nullable = false)
    private BigDecimal lineTotal;

    @Column(name = "line_cost")
    private BigDecimal lineCost;

    @Column(name = "line_profit")
    private BigDecimal lineProfit;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public Sale getSale() { return sale; }
    public void setSale(Sale sale) { this.sale = sale; }
    public UUID getBusinessId() { return businessId; }
    public void setBusinessId(UUID businessId) { this.businessId = businessId; }
    public UUID getProductId() { return productId; }
    public void setProductId(UUID productId) { this.productId = productId; }
    public String getProductNameSnapshot() { return productNameSnapshot; }
    public void setProductNameSnapshot(String productNameSnapshot) { this.productNameSnapshot = productNameSnapshot; }
    public String getBaseUnitSnapshot() { return baseUnitSnapshot; }
    public void setBaseUnitSnapshot(String baseUnitSnapshot) { this.baseUnitSnapshot = baseUnitSnapshot; }
    public BigDecimal getInputQuantity() { return inputQuantity; }
    public void setInputQuantity(BigDecimal inputQuantity) { this.inputQuantity = inputQuantity; }
    public String getInputUnit() { return inputUnit; }
    public void setInputUnit(String inputUnit) { this.inputUnit = inputUnit; }
    public BigDecimal getBaseQuantity() { return baseQuantity; }
    public void setBaseQuantity(BigDecimal baseQuantity) { this.baseQuantity = baseQuantity; }
    public BigDecimal getUnitSellingPrice() { return unitSellingPrice; }
    public void setUnitSellingPrice(BigDecimal unitSellingPrice) { this.unitSellingPrice = unitSellingPrice; }
    public BigDecimal getUnitPurchaseCost() { return unitPurchaseCost; }
    public void setUnitPurchaseCost(BigDecimal unitPurchaseCost) { this.unitPurchaseCost = unitPurchaseCost; }
    public BigDecimal getLineDiscount() { return lineDiscount; }
    public void setLineDiscount(BigDecimal lineDiscount) { this.lineDiscount = lineDiscount; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
    public BigDecimal getLineCost() { return lineCost; }
    public void setLineCost(BigDecimal lineCost) { this.lineCost = lineCost; }
    public BigDecimal getLineProfit() { return lineProfit; }
    public void setLineProfit(BigDecimal lineProfit) { this.lineProfit = lineProfit; }
}
