package com.best4u.backend.product.entity;

import java.math.BigDecimal;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// A seller-defined option of a product (e.g. "M / Red") with its own list
// price and stock. A product either has no variants (it is sold as is) or
// one or more, and then every purchase must pick one.
@Entity
@Table(name = "product_variant")
@Getter
@Setter
@NoArgsConstructor
public class ProductVariant extends BaseEntity {

    @Column(nullable = false)
    private Long productId;

    @Column(nullable = false)
    private String name;

    // List price, before the product's sale discount.
    @Column(nullable = false)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer stockQuantity = 0;
}
