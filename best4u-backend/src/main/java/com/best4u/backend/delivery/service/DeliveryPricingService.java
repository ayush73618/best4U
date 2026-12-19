package com.best4u.backend.delivery.service;

import java.math.BigDecimal;

import com.best4u.backend.delivery.dto.CartSummaryResponse;
import com.best4u.backend.delivery.dto.CartSummaryResponse.DeliveryGroup;
import com.best4u.backend.delivery.entity.DeliverySettings;
import com.best4u.backend.delivery.repository.DeliverySettingsRepository;
import com.best4u.backend.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The single place delivery is calculated. The cart summary and checkout
// both call this, so what the customer sees is exactly what they are
// charged. Lines are grouped by seller; each seller's own settings apply
// (falling back to the store default, then to free delivery / no estimate).
@Service
public class DeliveryPricingService {

    public record Line(Long itemId, Long sellerId, BigDecimal lineTotal) {}

    private final DeliverySettingsRepository settingsRepository;
    private final SellerProfileRepository sellerProfileRepository;

    public DeliveryPricingService(DeliverySettingsRepository settingsRepository,
                                  SellerProfileRepository sellerProfileRepository) {
        this.settingsRepository = settingsRepository;
        this.sellerProfileRepository = sellerProfileRepository;
    }

    public CartSummaryResponse price(List<Line> lines) {
        Map<Long, List<Line>> bySeller = new LinkedHashMap<>(); // null key = no seller
        for (Line line : lines) {
            bySeller.computeIfAbsent(line.sellerId(), k -> new ArrayList<>()).add(line);
        }

        DeliverySettings storeDefault = settingsRepository.findBySellerIdIsNull().orElse(null);

        List<DeliveryGroup> groups = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal fee = BigDecimal.ZERO;
        Integer etaMin = null;
        Integer etaMax = null;

        for (Map.Entry<Long, List<Line>> entry : bySeller.entrySet()) {
            Long sellerId = entry.getKey();
            DeliverySettings settings = sellerId == null
                    ? null : settingsRepository.findBySellerId(sellerId).orElse(null);
            if (settings == null) settings = storeDefault;

            BigDecimal groupSubtotal = entry.getValue().stream().map(Line::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal threshold = settings == null ? null : settings.getFreeDeliveryThreshold();
            BigDecimal configuredFee = settings == null || settings.getDeliveryFee() == null
                    ? BigDecimal.ZERO : settings.getDeliveryFee();

            boolean free = threshold != null && groupSubtotal.compareTo(threshold) >= 0;
            BigDecimal groupFee = free ? BigDecimal.ZERO : configuredFee;
            BigDecimal amountToFree = (threshold != null && configuredFee.signum() > 0 && !free)
                    ? threshold.subtract(groupSubtotal) : null;

            Integer minDays = settings == null ? null : settings.getMinDays();
            Integer maxDays = settings == null ? null : settings.getMaxDays();
            // The slowest seller decides when the whole order is complete.
            if (minDays != null && maxDays != null) {
                etaMin = etaMin == null ? minDays : Math.max(etaMin, minDays);
                etaMax = etaMax == null ? maxDays : Math.max(etaMax, maxDays);
            }

            String sellerName = sellerId == null ? null
                    : sellerProfileRepository.findByUserId(sellerId).map(p -> p.getShopName()).orElse(null);

            groups.add(new DeliveryGroup(
                    sellerId, sellerName,
                    entry.getValue().stream().map(Line::itemId).toList(),
                    groupSubtotal, groupFee, threshold, amountToFree, minDays, maxDays));

            subtotal = subtotal.add(groupSubtotal);
            fee = fee.add(groupFee);
        }

        // Delivery only: discount, tax and the coupon are added by OrderPricingService.
        return new CartSummaryResponse(subtotal, BigDecimal.ZERO, BigDecimal.ZERO, fee, subtotal.add(fee), null, null, etaMin, etaMax, groups);
    }
}
