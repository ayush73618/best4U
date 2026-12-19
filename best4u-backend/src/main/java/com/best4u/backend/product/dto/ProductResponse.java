package com.best4u.backend.product.dto;

import java.math.BigDecimal;

import com.best4u.backend.product.entity.ProductStatus;
import lombok.Builder;
import lombok.Value;

import java.util.List;

@Value
@Builder
public class ProductResponse {
    Long id;
    String name;
    String description;
    // What the customer pays: the list price after any sale discount. For a
    // product with variants, the lowest variant's price.
    BigDecimal price;
    // Before the sale discount; equals price when there is no discount.
    BigDecimal listPrice;
    // 0 when there is no sale.
    Double discountPercent;
    // Tax rate added on top at checkout (product, seller default or store
    // default); 0 when none applies.
    Double taxPercent;
    Long categoryId;
    Integer stockQuantity;
    boolean inStock;
    List<String> imageUrls;
    String imageUrl; // convenience: first of imageUrls, or null - saves every frontend list view from re-deriving this
    ProductStatus status;
    String sellerName; // shop name from SellerProfile, null for products with no seller
    // Empty when the product is sold without options
    List<VariantResponse> variants;
    // Aggregated from reviews - 0.0 and 0 when no reviews exist yet
    double averageRating;
    long reviewCount;
}
