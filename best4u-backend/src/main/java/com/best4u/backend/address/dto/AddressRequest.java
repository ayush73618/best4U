package com.best4u.backend.address.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddressRequest {
    @Size(max = 40, message = "Label can be at most 40 characters.")
    private String label;

    @NotBlank(message = "Full name is required.")
    @Size(max = 100, message = "Name is too long.")
    private String fullName;

    // Accepts "9876543210", "+91 98765 43210" etc.; the service normalises it to 10 digits.
    @NotBlank(message = "Phone number is required.")
    @Size(max = 20, message = "Phone number is too long.")
    private String phone;

    @NotBlank(message = "Address line 1 is required.")
    @Size(max = 150, message = "Address line 1 is too long.")
    private String line1;

    @Size(max = 150, message = "Address line 2 is too long.")
    private String line2;

    @NotBlank(message = "City is required.")
    @Size(max = 80, message = "City is too long.")
    private String city;

    @NotBlank(message = "State is required.")
    @Size(max = 80, message = "State is too long.")
    private String state;

    @NotBlank(message = "PIN code is required.")
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = "PIN code must be 6 digits.")
    private String pincode;

    // Make this the default address.
    private Boolean makeDefault;
}
