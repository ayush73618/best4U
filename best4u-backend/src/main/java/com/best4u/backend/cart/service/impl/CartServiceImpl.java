// service/impl/CartServiceImpl.java
package com.best4u.backend.cart.service.impl;

import com.best4u.backend.cart.dto.CartItemRequest;
import com.best4u.backend.cart.dto.CartItemResponse;
import com.best4u.backend.cart.dto.CartMapper;
import com.best4u.backend.cart.entity.CartItem;
import com.best4u.backend.cart.repository.CartRepository;
import com.best4u.backend.cart.service.CartService;
import com.best4u.backend.common.ApiException;
import com.best4u.backend.delivery.dto.CartSummaryResponse;
import com.best4u.backend.pricing.OrderPricingService;
import com.best4u.backend.pricing.OrderPricingService.PricedLine;
import com.best4u.backend.product.entity.Product;
import com.best4u.backend.product.entity.ProductVariant;
import com.best4u.backend.product.repository.ProductRepository;
import com.best4u.backend.product.repository.ProductVariantRepository;
import com.best4u.backend.security.AuthUtil;
import com.best4u.backend.user.repository.SellerProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final SellerProfileRepository sellerProfileRepository;
    private final OrderPricingService pricingService;

    public CartServiceImpl(CartRepository cartRepository, ProductRepository productRepository,
                           ProductVariantRepository variantRepository,
                           SellerProfileRepository sellerProfileRepository,
                           OrderPricingService pricingService) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.sellerProfileRepository = sellerProfileRepository;
        this.pricingService = pricingService;
    }

    @Override
    public List<CartItemResponse> viewCart() {
        Long userId = AuthUtil.currentUserId();
        return cartRepository.findByUserId(userId).stream()
                .map(item -> toResponse(pricingService.line(item)))
                .toList();
    }

    @Override
    public CartSummaryResponse summary(String couponCode) {
        Long userId = AuthUtil.currentUserId();
        return pricingService.priceCart(cartRepository.findByUserId(userId), couponCode, false).summary();
    }

    @Override
    @Transactional
    public CartItemResponse addOrUpdateItem(CartItemRequest request) {
        Long userId = AuthUtil.currentUserId();
        Product product = productRepository.findById(request.getProductId())
                .filter(p -> p.getStatus() == com.best4u.backend.product.entity.ProductStatus.APPROVED)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found."));

        // A product with options must be bought with one of them.
        ProductVariant variant = null;
        if (variantRepository.existsByProductId(product.getId())) {
            if (request.getVariantId() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose an option first.");
            }
            variant = variantRepository.findById(request.getVariantId())
                    .filter(v -> v.getProductId().equals(product.getId()))
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "That option isn't available."));
        }

        int available = variant != null ? variant.getStockQuantity() : product.getStockQuantity();
        if (request.getQuantity() > available) {
            throw new ApiException(HttpStatus.CONFLICT,
                    available <= 0 ? "That item is out of stock." : "Only " + available + " available.");
        }

        // Adding something already in the cart updates its quantity rather
        // than creating a second row.
        Long variantId = variant == null ? null : variant.getId();
        CartItem item = (variantId == null
                ? cartRepository.findByUserIdAndProductIdAndVariantIdIsNull(userId, product.getId())
                : cartRepository.findByUserIdAndProductIdAndVariantId(userId, product.getId(), variantId))
                .orElseGet(() -> {
                    CartItem newItem = new CartItem();
                    newItem.setUserId(userId);
                    newItem.setProductId(product.getId());
                    newItem.setVariantId(variantId);
                    return newItem;
                });

        item.setQuantity(request.getQuantity());
        return toResponse(pricingService.line(cartRepository.save(item)));
    }

    @Override
    @Transactional
    public void removeItem(Long cartItemId) {
        Long userId = AuthUtil.currentUserId();
        CartItem item = cartRepository.findByIdAndUserId(cartItemId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Cart item not found."));
        cartRepository.delete(item);
    }

    @Override
    @Transactional
    public void clearCart() {
        cartRepository.deleteByUserId(AuthUtil.currentUserId());
    }

    private CartItemResponse toResponse(PricedLine line) {
        Long sellerId = line.product().getSellerId();
        String sellerName = sellerId == null ? null
                : sellerProfileRepository.findByUserId(sellerId).map(p -> p.getShopName()).orElse(null);
        return CartMapper.toResponse(line, sellerName);
    }
}
