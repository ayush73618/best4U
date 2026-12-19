package com.best4u.backend.coupon.dto;

import java.math.BigDecimal;

import com.best4u.backend.coupon.entity.CouponType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.time.Instant;

@Data
public class CouponRequest {
    @NotBlank(message = "Code is required.")
    @Pattern(regexp = "^[A-Za-z0-9_-]{3,20}$",
            message = "Code must be 3-20 letters, numbers, - or _.")
    private String code;

    @NotNull(message = "Type is required.")
    private CouponType type;

    @NotNull(message = "Value is required.")
    @Positive(message = "Value must be greater than 0.")
    private BigDecimal value;

    @PositiveOrZero(message = "Minimum order cannot be negative.")
    private BigDecimal minOrderAmount;

    @Positive(message = "Maximum discount must be greater than 0.")
    private BigDecimal maxDiscount;

    private Instant expiresAt;

    @Min(value = 1, message = "Usage limit must be at least 1.")
    private Integer usageLimit;

    private Boolean active;
}
