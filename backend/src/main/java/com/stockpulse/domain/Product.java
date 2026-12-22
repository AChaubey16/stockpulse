package com.stockpulse.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "products")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {

    @Id
    private String id;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Category category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal currentPrice;

    private int stockLevel;
    private int reorderThreshold;

    // shortcut: counts orders forever, not the last 24h; use a timestamped orders table when velocity must decay
    private int demandVelocity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductStatus status;

    @Version
    @JsonIgnore
    private Long version;

    // Sprint 2 placeholders: stored but not used yet
    @JsonIgnore
    @Column(precision = 12, scale = 2)
    private BigDecimal costPrice;
    @JsonIgnore
    @Column(precision = 12, scale = 2)
    private BigDecimal marginFloor;
    @JsonIgnore
    private String supplierId;

    public Product(String sku, String name, Category category, BigDecimal currentPrice, int stockLevel, int reorderThreshold) {
        this.id = "PRD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.sku = sku;
        this.name = name;
        this.category = category;
        this.currentPrice = currentPrice;
        this.stockLevel = stockLevel;
        this.reorderThreshold = reorderThreshold;
        refreshStatus(false);
    }

    public void recordOrder(int quantity) {
        stockLevel -= quantity;
        demandVelocity++;
    }

    public void setStockLevel(int stockLevel) {
        this.stockLevel = stockLevel;
    }

    public void setCurrentPrice(BigDecimal currentPrice) {
        this.currentPrice = currentPrice;
    }

    @JsonIgnore
    public boolean isBelowThreshold() {
        return stockLevel < reorderThreshold;
    }

    /** The whole product lifecycle in one place. Call after any change to stock or pending pricing suggestions. */
    public void refreshStatus(boolean pricingPending) {
        status = stockLevel == 0 ? ProductStatus.OUT_OF_STOCK
                : pricingPending ? ProductStatus.PRICE_REVIEW_PENDING
                : ProductStatus.ACTIVE;
    }
}
