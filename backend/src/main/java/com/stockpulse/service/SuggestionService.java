package com.stockpulse.service;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import com.stockpulse.domain.*;
import com.stockpulse.strategy.CommerceAdvisor;
import com.stockpulse.strategy.ProductContext;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Turns strategy advice into saved suggestions, and applies the human decision on them. */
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

    public PricingSuggestion decidePricing(Long id, SuggestionStatus decision) {
        return decide(id, decision, pricingSuggestions);
    }

    public ReorderSuggestion decideReorder(Long id, SuggestionStatus decision) {
        return decide(id, decision, reorderSuggestions);
    }

    /** Returns the existing suggestion when one is already pending for this product and reason. */
    // Not @Transactional on purpose: the strategy may wait seconds on an LLM and must not hold a connection.
    private <S extends Suggestion> S suggest(String productId, TriggerReason reason, SuggestionRepository<S> repo,
                                             Function<ProductContext, S> advise) {
        String key = Suggestion.pendingKey(productId, reason);
        Optional<S> pending = repo.findByPendingKey(key);
        if (pending.isPresent()) {
            return pending.get();
        }

        Product product = products.findById(productId).orElseThrow(() -> productNotFound(productId));
        double average = products.averagePeerVelocity(product.getCategory(), productId);
        S suggestion = advise.apply(ProductContext.of(product, average, reason));

        try {
            return tx.execute(status -> {
                Product locked = products.findForUpdate(productId).orElseThrow(() -> productNotFound(productId));
                S saved = repo.saveAndFlush(suggestion);
                refreshStatus(locked);
                return saved;
            });
        } catch (DataIntegrityViolationException e) {
            // Another thread saved the same suggestion while we were waiting for advice: use theirs
            return repo.findByPendingKey(key).orElseThrow(() -> e);
        }
    }

    private <S extends Suggestion> S decide(Long id, SuggestionStatus decision, SuggestionRepository<S> repo) {
        if (decision == SuggestionStatus.PENDING) {
            throw new IllegalArgumentException("status must be ACCEPTED or REJECTED");
        }
        return tx.execute(status -> {
            // Lock the product before loading the suggestion, so two decisions cannot both see it as pending
            Product product = repo.findProductId(id).flatMap(products::findForUpdate)
                    .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Suggestion %d not found".formatted(id)));
            S suggestion = repo.findById(id).orElseThrow();
            if (suggestion.getStatus() != SuggestionStatus.PENDING) {
                throw new ResponseStatusException(CONFLICT, "Suggestion %d is already %s".formatted(id, suggestion.getStatus()));
            }
            suggestion.decide(decision);
            if (decision == SuggestionStatus.ACCEPTED) {
                suggestion.applyTo(product);
                // The others were calculated from the old price or stock
                repo.findByProductIdAndStatus(product.getId(), SuggestionStatus.PENDING)
                        .forEach(other -> other.decide(SuggestionStatus.REJECTED));
            }
            refreshStatus(product);
            return suggestion;
        });
    }

    private void refreshStatus(Product product) {
        product.refreshStatus(pricingSuggestions.existsByProductIdAndStatus(product.getId(), SuggestionStatus.PENDING));
    }

    private static ResponseStatusException productNotFound(String id) {
        return new ResponseStatusException(NOT_FOUND, "Product %s not found".formatted(id));
    }
}
