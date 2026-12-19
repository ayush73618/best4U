package com.best4u.backend.coupon.entity;

import java.math.BigDecimal;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

// A discount code. A seller's coupon only discounts that seller's items; a
// coupon with no sellerId is store-wide (created by an admin).
@Entity
@Table(name = "coupon")
@Getter
@Setter
@NoArgsConstructor
public class Coupon extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String code;

    // Null = store-wide.
    private Long sellerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CouponType type;

    // Percent (1-100) or a flat rupee amount, depending on type.
    @Column(nullable = false)
    private BigDecimal value;

    private BigDecimal minOrderAmount;

    // Cap for PERCENT coupons.
    private BigDecimal maxDiscount;

    private Instant expiresAt;

    private Integer usageLimit;

    @Column(nullable = false)
    private Integer usedCount = 0;

    @Column(nullable = false)
    private Boolean active = true;
}
