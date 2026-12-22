package com.stockpulse.web;

import com.stockpulse.domain.*;
import com.stockpulse.service.ProductService;
import com.stockpulse.service.SuggestionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    record StockRequest(@NotNull @PositiveOrZero @Max(1_000_000) Integer stockLevel) {
    }

    record OrderRequest(@NotNull @Positive Integer quantity) {
    }

    private final ProductService products;
    private final SuggestionService suggestions;

    @GetMapping
    List<Product> list(@RequestParam(required = false) ProductStatus status,
                       @RequestParam(required = false) Category category) {
        return products.search(status, category);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Product create(@Valid @RequestBody CreateProductRequest request) {
        return products.create(request);
    }

    @PatchMapping("/{id}/stock")
    Product updateStock(@PathVariable String id, @Valid @RequestBody StockRequest request) {
        return products.updateStock(id, request.stockLevel());
    }

    @PostMapping("/{id}/orders")
    Product order(@PathVariable String id, @Valid @RequestBody OrderRequest request) {
        return products.order(id, request.quantity());
    }

    @PostMapping("/{id}/suggest-pricing")
    PricingSuggestion suggestPricing(@PathVariable String id) {
        return suggestions.suggestPricing(id, TriggerReason.MANUAL);
    }

    @PostMapping("/{id}/suggest-reorder")
    ReorderSuggestion suggestReorder(@PathVariable String id) {
        return suggestions.suggestReorder(id, TriggerReason.MANUAL);
    }
}
