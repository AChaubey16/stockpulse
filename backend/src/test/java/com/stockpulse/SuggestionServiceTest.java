package com.stockpulse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stockpulse.domain.*;
import com.stockpulse.service.SuggestionService;
import java.util.List;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

/** Runs against the seed data; each test uses its own product. */
@SpringBootTest(properties = {"stockpulse.strategy=rule", "spring.datasource.url=jdbc:h2:mem:suggestions"})
class SuggestionServiceTest {

    @Autowired
    SuggestionService suggestions;
    @Autowired
    ProductRepository products;
    @Autowired
    PricingSuggestionRepository pricing;

    @Test
    void categoryAverageLeavesOutTheProductItself() {
        assertThat(products.averagePeerVelocity(Category.APPAREL, "PRD-008")).isEqualTo(7); // (12 + 2) / 2
    }

    @Test
    void parallelRequestsCreateOnePendingSuggestion() throws Exception {
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CyclicBarrier start = new CyclicBarrier(threads);
        List<Future<Long>> ids = IntStream.range(0, threads).mapToObj(i -> pool.submit(() -> {
            start.await();
            return suggestions.suggestPricing("PRD-007", TriggerReason.INVENTORY_LOW).getId();
        })).toList();
        for (Future<Long> id : ids) {
            assertThat(id.get()).isEqualTo(ids.get(0).get());
        }
        pool.shutdown();
        assertThat(pricing.findByProductIdAndStatus("PRD-007", SuggestionStatus.PENDING)).hasSize(1);
    }

    @Test
    void acceptUpdatesPriceAndStockAndClosesTheOtherPricingSuggestion() {
        var low = suggestions.suggestPricing("PRD-003", TriggerReason.INVENTORY_LOW);
        var manual = suggestions.suggestPricing("PRD-003", TriggerReason.MANUAL);
        var reorder = suggestions.suggestReorder("PRD-003", TriggerReason.INVENTORY_LOW);
        assertThat(product().getStatus()).isEqualTo(ProductStatus.PRICE_REVIEW_PENDING);

        suggestions.decidePricing(low.getId(), SuggestionStatus.ACCEPTED);
        assertThat(product().getCurrentPrice()).isEqualTo("27.49");
        assertThat(product().getStatus()).isEqualTo(ProductStatus.ACTIVE);
        assertThat(pricing.findById(manual.getId()).orElseThrow().getStatus()).isEqualTo(SuggestionStatus.REJECTED);

        suggestions.decideReorder(reorder.getId(), SuggestionStatus.ACCEPTED);
        assertThat(product().getStockLevel()).isEqualTo(8 + 37);

        assertThatThrownBy(() -> suggestions.decidePricing(low.getId(), SuggestionStatus.REJECTED))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
    }

    private Product product() {
        return products.findById("PRD-003").orElseThrow();
    }
}
