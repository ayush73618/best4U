package com.best4u.backend.delivery.repository;

import com.best4u.backend.delivery.entity.DeliverySettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeliverySettingsRepository extends JpaRepository<DeliverySettings, Long> {
    Optional<DeliverySettings> findBySellerId(Long sellerId);
    Optional<DeliverySettings> findBySellerIdIsNull();
}
