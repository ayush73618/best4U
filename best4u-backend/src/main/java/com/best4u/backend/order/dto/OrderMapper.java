package com.best4u.backend.order.dto;

import java.math.BigDecimal;

import com.best4u.backend.order.entity.Order;
import com.best4u.backend.order.entity.OrderItem;

import java.util.List;

public class OrderMapper {
    private OrderMapper() {}

    public static OrderResponse toResponse(Order order, List<OrderItem> items) {
        return OrderResponse.builder()
                .id(order.getId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                // Older orders have no snapshot: items total = order total, no fee.
                .subtotal(order.getSubtotal() != null ? order.getSubtotal() : order.getTotalAmount())
                .deliveryFee(order.getDeliveryFee() != null ? order.getDeliveryFee() : BigDecimal.ZERO)
                .discountAmount(order.getDiscountAmount() != null ? order.getDiscountAmount() : BigDecimal.ZERO)
                .taxAmount(order.getTaxAmount() != null ? order.getTaxAmount() : BigDecimal.ZERO)
                .couponCode(order.getCouponCode())
                .etaMinDays(order.getEtaMinDays())
                .etaMaxDays(order.getEtaMaxDays())
                .shippingAddress(order.getShipLine1() == null ? null : ShippingAddress.builder()
                        .fullName(order.getShipName()).phone(order.getShipPhone())
                        .line1(order.getShipLine1()).line2(order.getShipLine2())
                        .city(order.getShipCity()).state(order.getShipState()).pincode(order.getShipPincode())
                        .build())
                .items(items.stream().map(OrderMapper::toItemResponse).toList())
                .createdAt(order.getCreatedAt())
                .build();
    }

    private static OrderItemResponse toItemResponse(OrderItem item) {
        return OrderItemResponse.builder()
                .productId(item.getProductId())
                .variantName(item.getVariantName())
                .quantity(item.getQuantity())
                .priceAtPurchase(item.getPriceAtPurchase())
                .productName(item.getProductName())
                .imageUrl(item.getImageUrl())
                .build();
    }
}