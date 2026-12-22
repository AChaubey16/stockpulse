package com.stockpulse.service;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import com.stockpulse.domain.*;
import com.stockpulse.loop.ProductSignal;
import com.stockpulse.loop.SpikeDetector;
import com.stockpulse.web.CreateProductRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Catalog, stock and orders. It never prices or reorders anything itself, it only announces what changed. */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository products;
    private final PricingSuggestionRepository pricingSuggestions;
    private final SpikeDetector spikes;
    private final ApplicationEventPublisher events;

    public List<Product> search(ProductStatus status, Category category) {
        return products.search(status, category);
    }

    @Transactional
    public Product create(CreateProductRequest r) {
        if (products.existsBySku(r.sku())) {
            throw new ResponseStatusException(CONFLICT, "SKU %s already exists".formatted(r.sku()));
        }
        Product product = products.save(
                new Product(r.sku(), r.name(), r.category(), r.currentPrice(), r.stockLevel(), r.reorderThreshold()));
        signalIfLow(product, TriggerReason.INITIAL);
        return product;
    }

    @Transactional
    public Product updateStock(String id, int stockLevel) {
        Product product = lock(id);
        product.setStockLevel(stockLevel);
        refreshStatus(product);
        signalIfLow(product, TriggerReason.INVENTORY_LOW);
        return product;
    }

    @Transactional
    public Product order(String id, int quantity) {
        Product product = lock(id);
        if (quantity > product.getStockLevel()) {
            throw new ResponseStatusException(CONFLICT,
                    "Only %d in stock, cannot order %d".formatted(product.getStockLevel(), quantity));
        }
        product.recordOrder(quantity);
        refreshStatus(product);
        signalIfLow(product, TriggerReason.INVENTORY_LOW);
        if (spikes.isSpike(product.getDemandVelocity(), products.averagePeerVelocity(product.getCategory(), id))) {
            events.publishEvent(new ProductSignal(id, TriggerReason.DEMAND_SPIKE));
        }
        return product;
    }

    private void signalIfLow(Product product, TriggerReason reason) {
        if (product.isBelowThreshold()) {
            events.publishEvent(new ProductSignal(product.getId(), reason));
        }
    }

    private Product lock(String id) {
        return products.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Product %s not found".formatted(id)));
    }

    private void refreshStatus(Product product) {
        product.refreshStatus(pricingSuggestions.existsByProductIdAndStatus(product.getId(), SuggestionStatus.PENDING));
    }
}
