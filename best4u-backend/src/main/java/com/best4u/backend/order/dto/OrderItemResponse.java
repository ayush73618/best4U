package com.best4u.backend.order.dto;

import java.math.BigDecimal;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class OrderItemResponse {
    Long productId;
    String variantName;
    Integer quantity;
    BigDecimal priceAtPurchase;
    String productName;
    String imageUrl;
}