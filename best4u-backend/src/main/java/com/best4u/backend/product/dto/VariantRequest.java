package com.best4u.backend.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class VariantRequest {
    @NotBlank(message = "Variant name is required.")
    private String name;

    @NotNull(message = "Variant price is required.")
    @Positive(message = "Variant price must be greater than 0.")
    private BigDecimal price;

    @NotNull(message = "Variant stock is required.")
    @Min(value = 0, message = "Variant stock can't be negative.")
    private Integer stockQuantity;
}
