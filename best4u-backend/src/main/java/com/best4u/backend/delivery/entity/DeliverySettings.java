package com.best4u.backend.delivery.entity;

import java.math.BigDecimal;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row per seller, plus at most one row with a null sellerId that acts
// as the store default (used for products that have no seller). The
// unique constraint on sellerId keeps it to one row each.
@Entity
@Table(name = "delivery_settings")
@Getter
@Setter
@NoArgsConstructor
public class DeliverySettings extends BaseEntity {

    @Column(unique = true)
    private Long sellerId;

    @Column(nullable = false)
    private BigDecimal deliveryFee = BigDecimal.ZERO;

    // Orders from this seller at or above this amount ship free. Null means
    // the fee always applies.
    private BigDecimal freeDeliveryThreshold;

    // Estimated delivery window in days. Both null means "no estimate".
    private Integer minDays;
    private Integer maxDays;

    // Tax in percent used for this seller's products that have no tax rate
    // of their own. Null = none set.
    private Double defaultTaxPercent;
}
