package com.stockpulse.strategy;

/** To add a strategy, declare a bean implementing this. Its name() becomes valid in PUT /config/strategy. */
public interface ReorderStrategy {

    String name();

    ReorderAdvice recommend(ProductContext ctx);
}
