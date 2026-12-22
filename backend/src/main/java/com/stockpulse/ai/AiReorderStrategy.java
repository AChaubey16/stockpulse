package com.stockpulse.ai;

import com.stockpulse.strategy.ReorderAdvice;
import com.stockpulse.strategy.ReorderStrategy;
import com.stockpulse.strategy.ProductContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Throws on any LLM problem; CommerceAdvisor then falls back to the rule. */
@Component
@RequiredArgsConstructor
public class AiReorderStrategy implements ReorderStrategy {

    private final LLMGateway llm;

    @Override
    public String name() {
        return "ai";
    }

    @Override
    public ReorderAdvice recommend(ProductContext ctx) {
        return AiReplies.reorder(llm.callLLM(Prompts.reorder(ctx)), ctx);
    }
}
