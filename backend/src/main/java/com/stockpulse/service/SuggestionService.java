package com.stockpulse.service;

import static org.springframework.http.HttpStatus.NOT_FOUND;

import com.stockpulse.domain.*;
import com.stockpulse.strategy.CommerceAdvisor;
import com.stockpulse.strategy.ProductContext;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Turns strategy advice into saved suggestions. */
@Service
@RequiredArgsConstructor
public class SuggestionService {

    private final ProductRepository products;
    private final PricingSuggestionRepository pricingSuggestions;
    private final ReorderSuggestionRepository reorderSuggestions;
    private final CommerceAdvisor advisor;
    private final TransactionTemplate tx;

    public PricingSuggestion suggestPricing(String productId, TriggerReason reason) {
        return suggest(productId, reason, pricingSuggestions, ctx -> new PricingSuggestion(ctx, advisor.pricing(ctx)));
    }

    public ReorderSuggestion suggestReorder(String productId, TriggerReason reason) {
        return suggest(productId, reason, reorderSuggestions, ctx -> new ReorderSuggestion(ctx, advisor.reorder(ctx)));
    }

    // Deliberately not @Transactional: the strategy may wait seconds on an LLM and must not hold a connection.
    private <S extends Suggestion> S suggest(String productId, TriggerReason reason, SuggestionRepository<S> repo,
                                             Function<ProductContext, S> advise) {
        Product product = products.findById(productId).orElseThrow(() -> productNotFound(productId));
        double average = products.averagePeerVelocity(product.getCategory(), productId);
        S suggestion = advise.apply(ProductContext.of(product, average, reason));

        return tx.execute(status -> {
            Product locked = products.findForUpdate(productId).orElseThrow(() -> productNotFound(productId));
            S saved = repo.saveAndFlush(suggestion);
            refreshStatus(locked);
            return saved;
        });
    }

    private void refreshStatus(Product product) {
        product.refreshStatus(pricingSuggestions.existsByProductIdAndStatus(product.getId(), SuggestionStatus.PENDING));
    }

    private static ResponseStatusException productNotFound(String id) {
        return new ResponseStatusException(NOT_FOUND, "Product %s not found".formatted(id));
    }
}
