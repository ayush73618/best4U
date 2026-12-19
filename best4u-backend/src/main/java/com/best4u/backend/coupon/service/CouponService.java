package com.best4u.backend.coupon.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.coupon.dto.CouponRequest;
import com.best4u.backend.coupon.dto.CouponResponse;
import com.best4u.backend.coupon.entity.Coupon;
import com.best4u.backend.coupon.entity.CouponType;
import com.best4u.backend.coupon.repository.CouponRepository;
import com.best4u.backend.delivery.service.DeliveryPricingService.Line;
import com.best4u.backend.pricing.PriceMath;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

// Coupon management (owner = a seller id, or null for the store) and the
// rules for applying a code to a cart.
@Service
public class CouponService {

    // The discount a code gives on a cart, and each line's share of it.
    public record Applied(Coupon coupon, BigDecimal discount, Map<Long, BigDecimal> shareByItemId) {}

    private final CouponRepository repository;

    public CouponService(CouponRepository repository) {
        this.repository = repository;
    }

    // ── Management ─────────────────────────────────────────────────────────

    public List<CouponResponse> list(Long ownerSellerId) {
        var coupons = ownerSellerId == null
                ? repository.findBySellerIdIsNullOrderByIdDesc()
                : repository.findBySellerIdOrderByIdDesc(ownerSellerId);
        return coupons.stream().map(CouponResponse::from).toList();
    }

    @Transactional
    public CouponResponse create(Long ownerSellerId, CouponRequest request) {
        String code = request.getCode().trim().toUpperCase();
        if (repository.existsByCode(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "That code is already in use.");
        }
        Coupon coupon = new Coupon();
        coupon.setSellerId(ownerSellerId);
        coupon.setCode(code);
        return CouponResponse.from(repository.save(fill(coupon, request)));
    }

    @Transactional
    public CouponResponse update(Long ownerSellerId, Long id, CouponRequest request) {
        Coupon coupon = owned(ownerSellerId, id);
        String code = request.getCode().trim().toUpperCase();
        if (!code.equals(coupon.getCode()) && repository.existsByCode(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "That code is already in use.");
        }
        coupon.setCode(code);
        return CouponResponse.from(repository.save(fill(coupon, request)));
    }

    @Transactional
    public void delete(Long ownerSellerId, Long id) {
        repository.delete(owned(ownerSellerId, id));
    }

    private Coupon owned(Long ownerSellerId, Long id) {
        return repository.findById(id)
                .filter(c -> Objects.equals(c.getSellerId(), ownerSellerId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Coupon not found."));
    }

    private Coupon fill(Coupon coupon, CouponRequest r) {
        if (r.getType() == CouponType.PERCENT && r.getValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A percentage coupon can't be more than 100%.");
        }
        coupon.setType(r.getType());
        coupon.setValue(r.getValue());
        coupon.setMinOrderAmount(r.getMinOrderAmount());
        coupon.setMaxDiscount(r.getType() == CouponType.PERCENT ? r.getMaxDiscount() : null);
        coupon.setExpiresAt(r.getExpiresAt());
        coupon.setUsageLimit(r.getUsageLimit());
        coupon.setActive(r.getActive() == null || r.getActive());
        return coupon;
    }

    // ── Applying a code to a cart ─────────────────────────────────────────

    // Throws ApiException (400) with a customer-friendly reason if the code
    // can't be used on this cart.
    public Applied apply(String rawCode, List<Line> lines) {
        String code = rawCode.trim().toUpperCase();
        Coupon coupon = repository.findByCode(code)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "That coupon code isn't valid."));

        if (!Boolean.TRUE.equals(coupon.getActive())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That coupon is no longer active.");
        }
        if (coupon.getExpiresAt() != null && coupon.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That coupon has expired.");
        }
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That coupon has been fully used.");
        }

        List<Line> eligible = lines.stream()
                .filter(l -> coupon.getSellerId() == null || coupon.getSellerId().equals(l.sellerId()))
                .toList();
        if (eligible.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That coupon doesn't apply to the items in your cart.");
        }

        BigDecimal eligibleTotal = eligible.stream().map(Line::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (coupon.getMinOrderAmount() != null && eligibleTotal.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This coupon needs a minimum order of ₹" + PriceMath.round2(coupon.getMinOrderAmount())
                            + (coupon.getSellerId() == null ? "." : " from this seller."));
        }

        BigDecimal discount = coupon.getType() == CouponType.PERCENT
                ? PriceMath.percentOf(eligibleTotal, coupon.getValue())
                : coupon.getValue();
        if (coupon.getType() == CouponType.PERCENT && coupon.getMaxDiscount() != null) {
            discount = discount.min(coupon.getMaxDiscount());
        }
        discount = PriceMath.round2(discount.min(eligibleTotal));

        // Split across the eligible lines in proportion to their value; the
        // last line absorbs any rounding difference so shares add up exactly.
        Map<Long, BigDecimal> shares = new HashMap<>();
        BigDecimal assigned = BigDecimal.ZERO;
        for (int i = 0; i < eligible.size(); i++) {
            Line line = eligible.get(i);
            BigDecimal share = (i == eligible.size() - 1 || eligibleTotal.signum() == 0)
                    ? PriceMath.round2(discount.subtract(assigned))
                    : discount.multiply(line.lineTotal()).divide(eligibleTotal, 2, RoundingMode.HALF_UP);
            shares.put(line.itemId(), share);
            assigned = assigned.add(share);
        }
        return new Applied(coupon, discount, shares);
    }
}
