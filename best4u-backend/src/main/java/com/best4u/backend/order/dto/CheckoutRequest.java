package com.best4u.backend.order.dto;

import lombok.Data;

@Data
public class CheckoutRequest {
    // Optional coupon code the customer applied in the cart.
    private String couponCode;
}
