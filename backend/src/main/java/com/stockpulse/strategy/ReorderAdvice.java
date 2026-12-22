package com.stockpulse.strategy;

import com.stockpulse.domain.Source;

public record ReorderAdvice(int recommendedQuantity, int leadTimeDays, double confidence, String reasoning, Source source) {

    // shortcut: one lead time for everything; read it from the supplier catalog in sprint 2
    public static final int DEFAULT_LEAD_TIME_DAYS = 7;
}
