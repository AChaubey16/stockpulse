package com.stockpulse.strategy;

import com.stockpulse.domain.Source;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class RulePricingStrategy implements PricingStrategy {

    @Override
    public String name() {
        return CommerceAdvisor.RULE;
    }

    @Override
    public PricingAdvice recommend(ProductContext ctx) {
        if (ctx.lowStock()) {
            return advice(ctx, "1.10", "Stock %d is below the reorder threshold %d: raise price 10%% to protect remaining units."
                    .formatted(ctx.stockLevel(), ctx.reorderThreshold()));
        }
        if (ctx.demandVelocity() > 2 * ctx.categoryAverage()) {
            return advice(ctx, "1.05", "Velocity %d is more than 2x the category average %.1f: raise price 5%% to capture demand."
                    .formatted(ctx.demandVelocity(), ctx.categoryAverage()));
        }
        return advice(ctx, "1", "Stock and demand are in the normal range: hold the price.");
    }

    private PricingAdvice advice(ProductContext ctx, String factor, String reasoning) {
        BigDecimal price = ctx.currentPrice().multiply(new BigDecimal(factor)).setScale(2, RoundingMode.HALF_UP);
        return new PricingAdvice(price, 0.6, reasoning, Source.RULE);
    }
}
