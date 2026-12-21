package com.best4u.backend.order.dto;

import lombok.Builder;
import lombok.Value;

/** The address an order ships to, as it was when the order was placed. */
@Value
@Builder
public class ShippingAddress {
    String fullName;
    String phone;
    String line1;
    String line2;
    String city;
    String state;
    String pincode;
}
