// dto/CartItemResponse.java
package com.best4u.backend.cart.dto;

import java.math.BigDecimal;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class CartItemResponse {
    Long id;
    Long productId;
    // Null for products sold without options.
    Long variantId;
    String variantName;
    String productName;
    // What the customer pays per unit (after the product's sale discount).
    BigDecimal unitPrice;
    // Per-unit price before the discount; equals unitPrice when none.
    BigDecimal listPrice;
    // Tax in percent that will be added at checkout.
    Double taxPercent;
    Integer quantity;
    BigDecimal lineTotal;
    String imageUrl;
    // Null for products that have no seller.
    Long sellerId;
    String sellerName;
}
