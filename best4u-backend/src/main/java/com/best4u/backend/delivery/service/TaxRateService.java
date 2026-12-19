package com.best4u.backend.delivery.service;

import com.best4u.backend.delivery.entity.DeliverySettings;
import com.best4u.backend.delivery.repository.DeliverySettingsRepository;
import com.best4u.backend.product.entity.Product;
import org.springframework.stereotype.Service;

// Which tax rate applies to a product: its own, else its seller's default,
// else the store default, else none (0).
@Service
public class TaxRateService {

    private final DeliverySettingsRepository settingsRepository;

    public TaxRateService(DeliverySettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    public double resolve(Product product) {
        if (product.getTaxPercent() != null) return product.getTaxPercent();

        if (product.getSellerId() != null) {
            Double sellerDefault = settingsRepository.findBySellerId(product.getSellerId())
                    .map(DeliverySettings::getDefaultTaxPercent).orElse(null);
            if (sellerDefault != null) return sellerDefault;
        }

        return settingsRepository.findBySellerIdIsNull()
                .map(DeliverySettings::getDefaultTaxPercent)
                .orElse(0.0);
    }
}
