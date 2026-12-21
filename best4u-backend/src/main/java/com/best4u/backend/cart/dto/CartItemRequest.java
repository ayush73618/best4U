// dto/CartItemRequest.java
package com.best4u.backend.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CartItemRequest {
    @NotNull(message = "Product is required.")
    private Long productId;

    // Required when the product has variants, ignored otherwise.
    private Long variantId;

    @NotNull(message = "Quantity is required.")
    @Min(value = 1, message = "Quantity must be at least 1.")
    @Max(value = 99, message = "You can add at most 99 of one item.")
    private Integer quantity;
}
