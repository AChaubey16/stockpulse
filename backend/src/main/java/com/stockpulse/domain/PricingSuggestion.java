package com.stockpulse.domain;

import com.stockpulse.strategy.PricingAdvice;
import com.stockpulse.strategy.ProductContext;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pricing_suggestions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PricingSuggestion extends Suggestion {

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal currentPrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal recommendedPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Direction direction;

    public PricingSuggestion(ProductContext ctx, PricingAdvice advice) {
        super(ctx.productId(), ctx.reason(), advice.confidence(), advice.reasoning(), advice.source());
        this.currentPrice = ctx.currentPrice();
        this.recommendedPrice = advice.recommendedPrice();
        this.direction = Direction.between(currentPrice, recommendedPrice);
    }

    @Override
    public void applyTo(Product product) {
        product.setCurrentPrice(recommendedPrice);
    }
}
