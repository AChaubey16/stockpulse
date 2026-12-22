package com.stockpulse.strategy;

import com.stockpulse.domain.Category;
import com.stockpulse.domain.Product;
import com.stockpulse.domain.TriggerReason;
import java.math.BigDecimal;

/** Everything a strategy may look at. A plain snapshot, so strategies never touch the database. */
public record ProductContext(String productId, String name, Category category, BigDecimal currentPrice,
                             int stockLevel, int reorderThreshold, int demandVelocity,
                             double categoryAverage, TriggerReason reason) {

    public static ProductContext of(Product p, double categoryAverage, TriggerReason reason) {
        return new ProductContext(p.getId(), p.getName(), p.getCategory(), p.getCurrentPrice(), p.getStockLevel(),
                p.getReorderThreshold(), p.getDemandVelocity(), categoryAverage, reason);
    }

    public boolean lowStock() {
        return stockLevel < reorderThreshold;
    }
}
