package com.stockpulse.web;

import com.stockpulse.strategy.CommerceAdvisor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/config/strategy")
@RequiredArgsConstructor
public class ConfigController {

    record StrategyBody(@NotBlank String strategy) {
    }

    private final CommerceAdvisor advisor;

    @GetMapping
    StrategyBody get() {
        return new StrategyBody(advisor.active());
    }

    @PutMapping
    StrategyBody set(@Valid @RequestBody StrategyBody body) {
        advisor.activate(body.strategy());
        return get();
    }
}
