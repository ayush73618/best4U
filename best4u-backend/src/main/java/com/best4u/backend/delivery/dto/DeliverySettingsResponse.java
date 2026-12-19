package com.best4u.backend.delivery.dto;

import java.math.BigDecimal;

import com.best4u.backend.delivery.entity.DeliverySettings;

public record DeliverySettingsResponse(
        BigDecimal deliveryFee,
        BigDecimal freeDeliveryThreshold,
        Integer minDays,
        Integer maxDays,
        Double defaultTaxPercent) {

    public static DeliverySettingsResponse from(DeliverySettings s) {
        return new DeliverySettingsResponse(
                s.getDeliveryFee(), s.getFreeDeliveryThreshold(), s.getMinDays(), s.getMaxDays(),
                s.getDefaultTaxPercent());
    }

    // What nobody has configured yet: free delivery, no estimate, no tax.
    public static DeliverySettingsResponse empty() {
        return new DeliverySettingsResponse(java.math.BigDecimal.ZERO, null, null, null, null);
    }
}
