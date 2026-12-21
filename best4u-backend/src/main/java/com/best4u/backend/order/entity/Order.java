// entity/Order.java
package com.best4u.backend.order.entity;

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

// Table named "customer_order", not "order" - ORDER is a reserved SQL
// keyword in Postgres (and most SQL dialects). Naming the table "order"
// would force every hand-written query to quote it and can break
// silently depending on the dialect's quoting behavior - easiest to
// just never collide with the keyword in the first place.
@Entity
@Table(name = "customer_order", indexes = {@jakarta.persistence.Index(columnList = "userId"), @jakarta.persistence.Index(columnList = "razorpayOrderId"), @jakarta.persistence.Index(columnList = "status")})
@Getter
@Setter
@NoArgsConstructor
public class Order extends BaseEntity {

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.PENDING;

    // Snapshots taken at checkout. Null on orders placed before delivery
    // charges existed (then totalAmount is simply the items total).
    private BigDecimal subtotal;
    private BigDecimal deliveryFee;
    private BigDecimal discountAmount;
    private BigDecimal taxAmount;
    private String couponCode;
    private Integer etaMinDays;
    private Integer etaMaxDays;

    // Where this order ships to - a copy taken at checkout (null on older orders).
    private String shipName;
    private String shipPhone;
    private String shipLine1;
    private String shipLine2;
    private String shipCity;
    private String shipState;
    private String shipPincode;

    private String razorpayOrderId;
    private String razorpayPaymentId;
}