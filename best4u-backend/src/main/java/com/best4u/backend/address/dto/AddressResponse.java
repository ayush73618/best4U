package com.best4u.backend.address.dto;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class AddressResponse {
    Long id;
    String label;
    String fullName;
    String phone;
    String line1;
    String line2;
    String city;
    String state;
    String pincode;
    @com.fasterxml.jackson.annotation.JsonProperty("isDefault")
    boolean defaultAddress;
}
