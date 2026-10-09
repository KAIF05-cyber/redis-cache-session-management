package com.kaif.rediscache.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank(message = "Product name is required")
        String name,

        String description,

        @NotNull(message = "Product price is required")
        @Positive(message = "Product price must be positive")
        BigDecimal price,

        @NotBlank(message = "Product category is required")
        String category,

        @NotNull(message = "Product stock is required")
        @Min(value = 0, message = "Product stock cannot be negative")
        Integer stock
) {
}
