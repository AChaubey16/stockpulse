package com.stockpulse.domain;

import com.stockpulse.strategy.ProductContext;
import com.stockpulse.strategy.ReorderAdvice;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "reorder_suggestions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReorderSuggestion extends Suggestion {

    private int currentStock;
    private int recommendedQuantity;
    private int leadTimeDays;

    public ReorderSuggestion(ProductContext ctx, ReorderAdvice advice) {
        super(ctx.productId(), ctx.reason(), advice.confidence(), advice.reasoning(), advice.source());
        this.currentStock = ctx.stockLevel();
        this.recommendedQuantity = advice.recommendedQuantity();
        this.leadTimeDays = advice.leadTimeDays();
    }

    @Override
    public void applyTo(Product product) {
        product.setStockLevel(product.getStockLevel() + recommendedQuantity);
    }
}
