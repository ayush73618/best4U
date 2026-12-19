package com.best4u.backend.product.entity;

import java.math.BigDecimal;

import com.best4u.backend.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "product", indexes = {@jakarta.persistence.Index(columnList = "categoryId"), @jakarta.persistence.Index(columnList = "sellerId"), @jakarta.persistence.Index(columnList = "status")})
@Getter
@Setter
@NoArgsConstructor
public class Product extends BaseEntity {

    @Column(nullable = false)
    private String name;

    private String description;

    // List price. For a product with variants this holds the lowest variant
    // price, and the variants carry the real prices.
    @Column(nullable = false)
    private BigDecimal price;

    // Sale discount in percent (null or 0 = none). The price customers pay
    // is price x (1 - discountPercent / 100).
    private Double discountPercent;

    // Tax in percent, added on top of the price. Null = use the seller's
    // default, then the store default (see TaxRateService).
    private Double taxPercent;

    @Column(nullable = false)
    private Long categoryId;

    @Column(nullable = false)
    private Integer stockQuantity = 0;

    // First entry is the thumbnail shown wherever a single image is
    // needed (cards, cart, order history) - same @ElementCollection
    // pattern already used for Habit.completedDates.
    @ElementCollection
    @CollectionTable(name = "product_images", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "image_url")
    private List<String> imageUrls = new ArrayList<>();

    // Null for seeded/system products (no real seller). Set to the
    // submitting user's ID for anything created through the seller form.
    private Long sellerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductStatus status = ProductStatus.PENDING_REVIEW;
}