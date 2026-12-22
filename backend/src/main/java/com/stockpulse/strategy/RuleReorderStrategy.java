package com.stockpulse.strategy;

import com.stockpulse.domain.Source;
import org.springframework.stereotype.Component;

@Component
public class RuleReorderStrategy implements ReorderStrategy {

    @Override
    public String name() {
        return CommerceAdvisor.RULE;
    }

    @Override
    public ReorderAdvice recommend(ProductContext ctx) {
        int quantity = Math.max(1, ctx.reorderThreshold() * 3 - ctx.stockLevel());
        return new ReorderAdvice(quantity, ReorderAdvice.DEFAULT_LEAD_TIME_DAYS, 0.6,
                "Restock to 3x the reorder threshold (%d) from current stock %d."
                        .formatted(ctx.reorderThreshold(), ctx.stockLevel()), Source.RULE);
    }
}
