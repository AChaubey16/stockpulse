package com.stockpulse.service;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import com.stockpulse.domain.*;
import com.stockpulse.web.CreateProductRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Catalog, stock and orders. It never prices or reorders anything itself. */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository products;
    private final PricingSuggestionRepository pricingSuggestions;

    public List<Product> search(ProductStatus status, Category category) {
        return products.search(status, category);
    }

    @Transactional
    public Product create(CreateProductRequest r) {
        if (products.existsBySku(r.sku())) {
            throw new ResponseStatusException(CONFLICT, "SKU %s already exists".formatted(r.sku()));
        }
        return products.save(new Product(r.sku(), r.name(), r.category(), r.currentPrice(), r.stockLevel(), r.reorderThreshold()));
    }

    @Transactional
    public Product updateStock(String id, int stockLevel) {
        Product product = lock(id);
        product.setStockLevel(stockLevel);
        refreshStatus(product);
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
        return product;
    }

    private Product lock(String id) {
        return products.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Product %s not found".formatted(id)));
    }

    private void refreshStatus(Product product) {
        product.refreshStatus(pricingSuggestions.existsByProductIdAndStatus(product.getId(), SuggestionStatus.PENDING));
    }
}
