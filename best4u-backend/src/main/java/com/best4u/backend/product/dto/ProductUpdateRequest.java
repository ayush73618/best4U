package com.best4u.backend.product.dto;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.List;

@Data
public class ProductUpdateRequest {
    // Price and stock can be updated without re-review - these are
    // operational changes, not catalog content changes. For a product with
    // variants, change them per variant instead.
    @Positive(message = "Price must be greater than 0.")
    private BigDecimal price;

    @Min(value = 0, message = "Stock can't be negative.")
    private Integer stockQuantity;

    // Name and description changes trigger re-review because they
    // affect what shoppers see and trust about the product.
    private String name;
    private String description;

    // Sale discount (0 removes it) and tax; also operational, no re-review.
    @DecimalMin(value = "0", message = "Discount can't be negative.")
    @DecimalMax(value = "90", message = "Discount can't be more than 90%.")
    private Double discountPercent;

    @DecimalMin(value = "0", message = "Tax can't be negative.")
    @DecimalMax(value = "100", message = "Tax can't be more than 100%.")
    private Double taxPercent;

    // true = drop this product's own tax rate and fall back to the
    // seller's / store default.
    private Boolean useDefaultTax;

    @Valid
    private List<VariantUpdate> variants;

    @lombok.Data
    public static class VariantUpdate {
        @NotNull(message = "Variant id is required.")
        private Long id;

        @Positive(message = "Variant price must be greater than 0.")
        private BigDecimal price;

        @Min(value = 0, message = "Variant stock can't be negative.")
        private Integer stockQuantity;
    }
}
