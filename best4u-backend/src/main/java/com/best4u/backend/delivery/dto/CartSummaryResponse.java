package com.best4u.backend.delivery.dto;

import java.math.BigDecimal;

import java.util.List;

// total = subtotal - discount + tax + deliveryFee. subtotal is at sale
// prices (after product discounts), before any coupon.
public record CartSummaryResponse(
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal tax,
        BigDecimal deliveryFee,
        BigDecimal total,
        String couponCode,
        String couponError,
        Integer etaMinDays,
        Integer etaMaxDays,
        List<DeliveryGroup> groups) {

    // One group per seller in the cart. sellerId / sellerName are null for
    // products with no seller.
    public record DeliveryGroup(
            Long sellerId,
            String sellerName,
            List<Long> itemIds,
            BigDecimal subtotal,
            BigDecimal deliveryFee,
            BigDecimal freeDeliveryThreshold,
            BigDecimal amountToFreeDelivery,
            Integer minDays,
            Integer maxDays) {}
}
