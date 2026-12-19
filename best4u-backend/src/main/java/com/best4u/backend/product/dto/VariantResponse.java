package com.best4u.backend.product.dto;

import java.math.BigDecimal;

// price = what the customer pays (after the product's sale discount);
// listPrice = before the discount.
public record VariantResponse(
        Long id,
        String name,
        BigDecimal price,
        BigDecimal listPrice,
        Integer stockQuantity,
        boolean inStock) {}
