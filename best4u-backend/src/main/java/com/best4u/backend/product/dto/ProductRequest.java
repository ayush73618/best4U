package com.best4u.backend.product.dto;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.List;

@Data
public class ProductRequest {
    @NotBlank(message = "Product name is required.")
    private String name;

    private String description;

    // Price and stock are required only when the product has no variants
    // (checked in ProductServiceImpl); with variants they come from them.
    @Positive(message = "Price must be greater than 0.")
    private BigDecimal price;

    @NotNull(message = "Category is required.")
    private Long categoryId;

    @Min(value = 0, message = "Stock can't be negative.")
    private Integer stockQuantity;

    @DecimalMin(value = "0", message = "Discount can't be negative.")
    @DecimalMax(value = "90", message = "Discount can't be more than 90%.")
    private Double discountPercent;

    @DecimalMin(value = "0", message = "Tax can't be negative.")
    @DecimalMax(value = "100", message = "Tax can't be more than 100%.")
    private Double taxPercent;

    @Valid
    private List<VariantRequest> variants;
}
