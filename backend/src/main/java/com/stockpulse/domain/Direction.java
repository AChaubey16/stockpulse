package com.stockpulse.domain;

import java.math.BigDecimal;

public enum Direction {
    INCREASE, DECREASE, HOLD;

    /** Always derived from the two prices, so it can never contradict them. */
    public static Direction between(BigDecimal current, BigDecimal recommended) {
        int change = recommended.compareTo(current);
        return change > 0 ? INCREASE : change < 0 ? DECREASE : HOLD;
    }
}
