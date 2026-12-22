package com.stockpulse.ai;

import com.stockpulse.strategy.PricingAdvice;
import com.stockpulse.strategy.PricingStrategy;
import com.stockpulse.strategy.ProductContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Throws on any LLM problem; CommerceAdvisor then falls back to the rule. */
@Component
@RequiredArgsConstructor
public class AiPricingStrategy implements PricingStrategy {

    private final LLMGateway llm;

    @Override
    public String name() {
        return "ai";
    }

    @Override
    public PricingAdvice recommend(ProductContext ctx) {
        return AiReplies.pricing(llm.callLLM(Prompts.pricing(ctx)), ctx);
    }
}
