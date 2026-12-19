// entity/OrderItem.java
package com.best4u.backend.order.entity;

import java.math.BigDecimal;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "order_item", indexes = @jakarta.persistence.Index(columnList = "orderId"))
@Getter
@Setter
@NoArgsConstructor
public class OrderItem extends BaseEntity {

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private Long productId;

    // Snapshots of the option bought; null for products without options.
    private Long variantId;
    private String variantName;

    // Tax charged on this line (after its share of any coupon).
    private BigDecimal taxAmount;

    @Column(nullable = false)
    private Integer quantity;

    // A SNAPSHOT of Product.price at the moment of purchase, copied in
    // at checkout - never a live join/lookup. If the product's price
    // changes next month, every past order must keep showing what the
    // customer actually paid, not today's price. This is a domain rule,
    // not an optimization.
    @Column(nullable = false)
    private BigDecimal priceAtPurchase;
    
 // OrderItem.java — add
    @Column(nullable = false)
    private String productName;
    
    // Who sells this line, copied from the product at purchase time.
    @Column(name = "seller_id")
    private Long sellerId;

    private String imageUrl; // nullable, snapshot of the product's image at purchase time
}