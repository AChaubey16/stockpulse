package com.stockpulse.web;

import com.stockpulse.domain.Category;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CreateProductRequest(
        @NotBlank @Size(max = 255) String sku,
        @NotBlank @Size(max = 255) String name,
        @NotNull Category category,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal currentPrice,
        @NotNull @PositiveOrZero @Max(1_000_000) Integer stockLevel,
        @NotNull @PositiveOrZero @Max(1_000_000) Integer reorderThreshold) {
}
