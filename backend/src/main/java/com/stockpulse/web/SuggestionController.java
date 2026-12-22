package com.stockpulse.web;

import com.stockpulse.domain.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SuggestionController {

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
}
