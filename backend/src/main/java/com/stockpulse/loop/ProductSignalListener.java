package com.stockpulse.loop;

import com.stockpulse.service.SuggestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** The agentic loop: a signal queues a pricing and a reorder suggestion for a human to approve. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductSignalListener {

    private final SuggestionService suggestions;

    // AFTER_COMMIT: we read the saved stock. @Async: the order response does not wait for the LLM.
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(ProductSignal signal) {
        run(signal, "pricing", () -> suggestions.suggestPricing(signal.productId(), signal.reason()));
        run(signal, "reorder", () -> suggestions.suggestReorder(signal.productId(), signal.reason()));
    }

    // Separate try blocks, so losing one suggestion never loses the other
    private void run(ProductSignal signal, String type, Runnable suggest) {
        try {
            suggest.run();
        } catch (RuntimeException e) {
            log.error("Could not save {} suggestion for {}", type, signal, e);
        }
    }
}
