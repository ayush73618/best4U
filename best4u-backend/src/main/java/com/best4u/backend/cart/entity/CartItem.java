// entity/CartItem.java
package com.best4u.backend.cart.entity;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row per (user, product, variant). variantId is null for products
// sold without options. Note: SQL treats nulls as distinct, so for those
// the one-row rule is enforced by CartServiceImpl's lookup, not the database.
@Entity
@Table(name = "cart_item", uniqueConstraints = @UniqueConstraint(columnNames = {"userId", "productId", "variantId"}))
@Getter
@Setter
@NoArgsConstructor
public class CartItem extends BaseEntity {

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Long productId;

    private Long variantId;

    @Column(nullable = false)
    private Integer quantity;
}
