package com.best4u.backend.cart.dto;

import com.best4u.backend.pricing.OrderPricingService.PricedLine;

public class CartMapper {
    private CartMapper() {}

    public static CartItemResponse toResponse(PricedLine line, String sellerName) {
        // Guard against empty imageUrls — get(0) throws IndexOutOfBoundsException
        // if a product was saved without images (possible during testing or
        // if a seed entry somehow had an empty list). null is the correct
        // fallback; the frontend already handles null with a placeholder.
        String thumbnail = line.product().getImageUrls().isEmpty()
                ? null
                : line.product().getImageUrls().get(0);

        return CartItemResponse.builder()
                .id(line.item().getId())
                .productId(line.product().getId())
                .variantId(line.variant() == null ? null : line.variant().getId())
                .variantName(line.variant() == null ? null : line.variant().getName())
                .productName(line.product().getName())
                .unitPrice(line.unitPrice())
                .listPrice(line.listUnitPrice())
                .taxPercent(line.taxPercent())
                .quantity(line.quantity())
                .lineTotal(line.lineTotal())
                .imageUrl(thumbnail)
                .sellerId(line.product().getSellerId())
                .sellerName(sellerName)
                .build();
    }
}
