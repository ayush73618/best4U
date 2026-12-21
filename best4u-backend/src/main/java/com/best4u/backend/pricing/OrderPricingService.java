package com.best4u.backend.pricing;

import java.math.BigDecimal;

import com.best4u.backend.cart.entity.CartItem;
import com.best4u.backend.common.ApiException;
import com.best4u.backend.coupon.service.CouponService;
import com.best4u.backend.delivery.dto.CartSummaryResponse;
import com.best4u.backend.delivery.service.DeliveryPricingService;
import com.best4u.backend.delivery.service.TaxRateService;
import com.best4u.backend.product.entity.Product;
import com.best4u.backend.product.entity.ProductVariant;
import com.best4u.backend.product.repository.ProductRepository;
import com.best4u.backend.product.repository.ProductVariantRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// The single place a cart is priced: sale prices, coupon, tax and delivery.
// The cart screen (GET /cart/summary) and checkout both call this, so what
// the customer sees is exactly what is charged.
//
//   line total  = sale unit price x quantity
//   tax         = (line total - the line's share of the coupon) x tax %
//   total       = subtotal - coupon discount + tax + delivery
@Service
public class OrderPricingService {

    public record PricedLine(
            CartItem item,
            Product product,
            ProductVariant variant,   // null when the product has no options
            int quantity,
            BigDecimal listUnitPrice,     // before the product's sale discount
            BigDecimal unitPrice,         // after it
            double taxPercent,
            BigDecimal lineTotal,
            BigDecimal couponShare,
            BigDecimal taxAmount) {

        public Long sellerId() {
            return product.getSellerId();
        }
    }

    public record PricedCart(List<PricedLine> lines, CartSummaryResponse summary) {}

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final TaxRateService taxRateService;
    private final DeliveryPricingService deliveryPricingService;
    private final CouponService couponService;

    public OrderPricingService(ProductRepository productRepository,
                               ProductVariantRepository variantRepository,
                               TaxRateService taxRateService,
                               DeliveryPricingService deliveryPricingService,
                               CouponService couponService) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.taxRateService = taxRateService;
        this.deliveryPricingService = deliveryPricingService;
        this.couponService = couponService;
    }

    // One cart line on its own (no coupon), e.g. for listing the cart.
    public PricedLine line(CartItem item) {
        Product product = productRepository.findById(item.getProductId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "A product in your cart no longer exists."));

        ProductVariant variant = null;
        if (item.getVariantId() != null) {
            variant = variantRepository.findById(item.getVariantId())
                    .filter(v -> v.getProductId().equals(product.getId()))
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                            "An option in your cart is no longer available."));
        }

        BigDecimal listUnit = PriceMath.round2(variant != null ? variant.getPrice() : product.getPrice());
        BigDecimal unit = PriceMath.salePrice(listUnit, product.getDiscountPercent());
        double taxPercent = taxRateService.resolve(product);
        BigDecimal lineTotal = PriceMath.round2(unit.multiply(BigDecimal.valueOf(item.getQuantity())));
        BigDecimal tax = PriceMath.percentOf(lineTotal, BigDecimal.valueOf(taxPercent));

        return new PricedLine(item, product, variant, item.getQuantity(),
                listUnit, unit, taxPercent, lineTotal, BigDecimal.ZERO, tax);
    }

    // strict = false (cart screen): a bad coupon is reported in couponError
    // and the cart still prices without it. strict = true (checkout): a bad
    // coupon throws, so nobody is charged a different amount than expected.
    public PricedCart priceCart(List<CartItem> items, String couponCode, boolean strict) {
        List<PricedLine> base = items.stream().map(this::line).toList();
        if (strict) {
            // Checkout only: a product that was rejected, or sent back for review after an edit,
            // must not be bought. (Viewing the cart still works so the shopper can remove it.)
            for (PricedLine l : base) {
                if (l.product().getStatus() != com.best4u.backend.product.entity.ProductStatus.APPROVED) {
                    throw new ApiException(HttpStatus.CONFLICT,
                            l.product().getName() + " is no longer available. Please remove it from your cart.");
                }
            }
        }

        List<DeliveryPricingService.Line> deliveryLines = base.stream()
                .map(l -> new DeliveryPricingService.Line(l.item().getId(), l.sellerId(), l.lineTotal()))
                .toList();
        CartSummaryResponse delivery = deliveryPricingService.price(deliveryLines);

        CouponService.Applied applied = null;
        String couponError = null;
        if (couponCode != null && !couponCode.isBlank()) {
            try {
                applied = couponService.apply(couponCode, deliveryLines);
            } catch (ApiException e) {
                if (strict) throw e;
                couponError = e.getMessage();
            }
        }
        Map<Long, BigDecimal> shares = applied == null ? Map.of() : applied.shareByItemId();

        List<PricedLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;
        for (PricedLine l : base) {
            BigDecimal share = shares.getOrDefault(l.item().getId(), BigDecimal.ZERO);
            BigDecimal lineTax = PriceMath.percentOf(l.lineTotal().subtract(share), BigDecimal.valueOf(l.taxPercent()));
            lines.add(new PricedLine(l.item(), l.product(), l.variant(), l.quantity(), l.listUnitPrice(),
                    l.unitPrice(), l.taxPercent(), l.lineTotal(), share, lineTax));
            subtotal = subtotal.add(l.lineTotal());
            tax = tax.add(lineTax);
        }
        subtotal = PriceMath.round2(subtotal);
        tax = PriceMath.round2(tax);
        BigDecimal discount = applied == null ? BigDecimal.ZERO : applied.discount();
        BigDecimal fee = PriceMath.round2(delivery.deliveryFee());
        BigDecimal total = PriceMath.round2(subtotal.subtract(discount).add(tax).add(fee));

        CartSummaryResponse summary = new CartSummaryResponse(
                subtotal, discount, tax, fee, total,
                applied == null ? null : applied.coupon().getCode(), couponError,
                delivery.etaMinDays(), delivery.etaMaxDays(), delivery.groups());
        return new PricedCart(lines, summary);
    }
}
