package com.best4u.backend.delivery.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

@Data
public class DeliverySettingsRequest {
    @NotNull(message = "Delivery fee is required.")
    @PositiveOrZero(message = "Delivery fee cannot be negative.")
    private BigDecimal deliveryFee;

    @PositiveOrZero(message = "Free delivery threshold cannot be negative.")
    private BigDecimal freeDeliveryThreshold;

    @Min(value = 1, message = "Minimum days must be at least 1.")
    private Integer minDays;

    @Min(value = 1, message = "Maximum days must be at least 1.")
    private Integer maxDays;

    @DecimalMin(value = "0", message = "Default tax cannot be negative.")
    @DecimalMax(value = "100", message = "Default tax cannot be more than 100%.")
    private Double defaultTaxPercent;
}
