// service/CartService.java
package com.best4u.backend.cart.service;

import com.best4u.backend.cart.dto.CartItemRequest;
import com.best4u.backend.cart.dto.CartItemResponse;
import com.best4u.backend.delivery.dto.CartSummaryResponse;

import java.util.List;

public interface CartService {
    List<CartItemResponse> viewCart();
    // Subtotal, discount, tax, per-seller delivery and total for the current
    // cart, optionally with a coupon code applied.
    CartSummaryResponse summary(String couponCode);
    CartItemResponse addOrUpdateItem(CartItemRequest request);
    void removeItem(Long cartItemId);
    void clearCart();
}
