package com.stockpulse.web;

import com.stockpulse.domain.*;
import com.stockpulse.service.SuggestionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SuggestionController {

    record DecisionRequest(@NotNull SuggestionStatus status) {
    }

    private final SuggestionService suggestions;
    private final PricingSuggestionRepository pricing;
    private final ReorderSuggestionRepository reorder;

    @GetMapping("/pricing-suggestions")
    List<PricingSuggestion> pricing(@RequestParam(required = false) SuggestionStatus status) {
        return pricing.search(status);
    }

    @GetMapping("/reorder-suggestions")
    List<ReorderSuggestion> reorder(@RequestParam(required = false) SuggestionStatus status) {
        return reorder.search(status);
    }

    @PatchMapping("/pricing-suggestions/{id}")
    PricingSuggestion decidePricing(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return suggestions.decidePricing(id, request.status());
    }

    @PatchMapping("/reorder-suggestions/{id}")
    ReorderSuggestion decideReorder(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return suggestions.decideReorder(id, request.status());
    }
}
