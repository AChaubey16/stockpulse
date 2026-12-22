package com.stockpulse;

import static org.assertj.core.api.Assertions.assertThat;

import com.stockpulse.domain.Category;
import com.stockpulse.domain.TriggerReason;
import com.stockpulse.strategy.ProductContext;
import com.stockpulse.strategy.RulePricingStrategy;
import com.stockpulse.strategy.RuleReorderStrategy;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RuleStrategiesTest {

    @ParameterizedTest
    @CsvSource({
            "19, 100, 110.00", // low stock wins over high velocity
            "20, 11,  105.00", // at the threshold is not low; velocity above 2x average
            "20, 10,  100.00", // exactly 2x average holds
    })
    void pricing(int stock, int velocity, BigDecimal expected) {
        assertThat(new RulePricingStrategy().recommend(context(stock, velocity)).recommendedPrice()).isEqualTo(expected);
    }

    @Test
    void reorderFillsToThreeTimesThresholdButNeverBelowOne() {
        assertThat(new RuleReorderStrategy().recommend(context(8, 0)).recommendedQuantity()).isEqualTo(52);
        assertThat(new RuleReorderStrategy().recommend(context(500, 0)).recommendedQuantity()).isEqualTo(1);
    }

    private static ProductContext context(int stock, int velocity) {
        return new ProductContext("P", "Thing", Category.HOME, new BigDecimal("100.00"), stock, 20, velocity, 5, TriggerReason.MANUAL);
    }
}
