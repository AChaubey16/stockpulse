package com.stockpulse.strategy;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Finds every strategy bean and runs the active one. HTTP and async callers both come through here. */
@Slf4j
@Component
public class CommerceAdvisor {

    public static final String RULE = "rule";

    private final Map<String, PricingStrategy> pricing;
    private final Map<String, ReorderStrategy> reorder;
    private volatile String active;

    public CommerceAdvisor(List<PricingStrategy> pricing, List<ReorderStrategy> reorder,
                           @Value("${stockpulse.strategy}") String initial) {
        this.pricing = pricing.stream().collect(Collectors.toMap(PricingStrategy::name, Function.identity()));
        this.reorder = reorder.stream().collect(Collectors.toMap(ReorderStrategy::name, Function.identity()));
        activate(initial);
    }

    public String active() {
        return active;
    }

    public void activate(String name) {
        if (!pricing.containsKey(name) && !reorder.containsKey(name)) {
            throw new IllegalArgumentException("Unknown strategy '%s'".formatted(name));
        }
        active = name;
    }

    // A strategy may cover only one contract (e.g. competitor pricing); the rule then covers the other.

    public PricingAdvice pricing(ProductContext ctx) {
        PricingStrategy rule = pricing.get(RULE);
        PricingStrategy chosen = pricing.getOrDefault(active, rule);
        return withFallback(ctx, "pricing", chosen::recommend, rule::recommend);
    }

    public ReorderAdvice reorder(ProductContext ctx) {
        ReorderStrategy rule = reorder.get(RULE);
        ReorderStrategy chosen = reorder.getOrDefault(active, rule);
        return withFallback(ctx, "reorder", chosen::recommend, rule::recommend);
    }

    // One fallback for every strategy and every caller, so a failing LLM can never lose a suggestion.
    private <A> A withFallback(ProductContext ctx, String type, Function<ProductContext, A> chosen,
                               Function<ProductContext, A> rule) {
        try {
            return chosen.apply(ctx);
        } catch (RuntimeException e) {
            log.warn("Strategy '{}' failed for {} of {} ({}), using the rule: {}", active, type, ctx.productId(), ctx.reason(), e.toString());
            return rule.apply(ctx);
        }
    }
}
