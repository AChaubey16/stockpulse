package com.stockpulse.strategy;

/** To add a strategy, declare a bean implementing this. Its name() becomes valid in PUT /config/strategy. */
public interface PricingStrategy {

    String name();

    PricingAdvice recommend(ProductContext ctx);
}
