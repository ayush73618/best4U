package com.best4u.backend.order.dto;

import java.math.BigDecimal;

import com.best4u.backend.order.entity.OrderStatus;
import lombok.Builder;
import lombok.Value;

import java.time.Instant;
import java.util.List;

@Value
@Builder
public class OrderResponse {
    Long id;
    OrderStatus status;
    BigDecimal totalAmount;
    BigDecimal subtotal;
    BigDecimal deliveryFee;
    BigDecimal discountAmount;
    BigDecimal taxAmount;
    String couponCode;
    // Estimated delivery window saved at checkout; null if none was set.
    Integer etaMinDays;
    Integer etaMaxDays;
    // Null on orders placed before delivery addresses were collected.
    ShippingAddress shippingAddress;
    List<OrderItemResponse> items;
    Instant createdAt;
}