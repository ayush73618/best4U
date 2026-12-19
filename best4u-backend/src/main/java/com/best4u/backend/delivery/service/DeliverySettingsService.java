package com.best4u.backend.delivery.service;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.delivery.dto.DeliverySettingsRequest;
import com.best4u.backend.delivery.dto.DeliverySettingsResponse;
import com.best4u.backend.delivery.entity.DeliverySettings;
import com.best4u.backend.delivery.repository.DeliverySettingsRepository;
import com.best4u.backend.security.AuthUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliverySettingsService {

    private final DeliverySettingsRepository repository;

    public DeliverySettingsService(DeliverySettingsRepository repository) {
        this.repository = repository;
    }

    public DeliverySettingsResponse getMine() {
        return repository.findBySellerId(AuthUtil.currentUserId())
                .map(DeliverySettingsResponse::from)
                .orElseGet(DeliverySettingsResponse::empty);
    }

    @Transactional
    public DeliverySettingsResponse saveMine(DeliverySettingsRequest request) {
        Long sellerId = AuthUtil.currentUserId();
        DeliverySettings settings = repository.findBySellerId(sellerId).orElseGet(() -> {
            DeliverySettings s = new DeliverySettings();
            s.setSellerId(sellerId);
            return s;
        });
        return save(settings, request);
    }

    public DeliverySettingsResponse getDefault() {
        return repository.findBySellerIdIsNull()
                .map(DeliverySettingsResponse::from)
                .orElseGet(DeliverySettingsResponse::empty);
    }

    @Transactional
    public DeliverySettingsResponse saveDefault(DeliverySettingsRequest request) {
        DeliverySettings settings = repository.findBySellerIdIsNull().orElseGet(DeliverySettings::new);
        return save(settings, request);
    }

    private DeliverySettingsResponse save(DeliverySettings settings, DeliverySettingsRequest request) {
        boolean hasMin = request.getMinDays() != null;
        boolean hasMax = request.getMaxDays() != null;
        if (hasMin != hasMax) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Enter both minimum and maximum days, or leave both empty.");
        }
        if (hasMin && request.getMinDays() > request.getMaxDays()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Minimum days cannot be more than maximum days.");
        }
        settings.setDeliveryFee(request.getDeliveryFee());
        settings.setFreeDeliveryThreshold(request.getFreeDeliveryThreshold());
        settings.setMinDays(request.getMinDays());
        settings.setMaxDays(request.getMaxDays());
        settings.setDefaultTaxPercent(request.getDefaultTaxPercent());
        return DeliverySettingsResponse.from(repository.save(settings));
    }
}
