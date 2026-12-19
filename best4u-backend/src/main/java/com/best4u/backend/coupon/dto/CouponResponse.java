package com.best4u.backend.coupon.dto;

import java.math.BigDecimal;

import com.best4u.backend.coupon.entity.Coupon;
import com.best4u.backend.coupon.entity.CouponType;

import java.time.Instant;

public record CouponResponse(
        Long id,
        String code,
        CouponType type,
        BigDecimal value,
        BigDecimal minOrderAmount,
        BigDecimal maxDiscount,
        Instant expiresAt,
        Integer usageLimit,
        Integer usedCount,
        boolean active) {

    public static CouponResponse from(Coupon c) {
        return new CouponResponse(c.getId(), c.getCode(), c.getType(), c.getValue(),
                c.getMinOrderAmount(), c.getMaxDiscount(), c.getExpiresAt(), c.getUsageLimit(),
                c.getUsedCount(), Boolean.TRUE.equals(c.getActive()));
    }
}
