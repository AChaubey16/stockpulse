package com.stockpulse.strategy;

import com.stockpulse.domain.Source;
import java.math.BigDecimal;

public record PricingAdvice(BigDecimal recommendedPrice, double confidence, String reasoning, Source source) {
}
