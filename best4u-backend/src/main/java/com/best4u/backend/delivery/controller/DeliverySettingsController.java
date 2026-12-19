package com.best4u.backend.delivery.controller;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.delivery.dto.DeliverySettingsRequest;
import com.best4u.backend.delivery.dto.DeliverySettingsResponse;
import com.best4u.backend.delivery.service.DeliverySettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

// A seller's own delivery settings. Restricted to ROLE_SELLER in SecurityConfig.
@RestController
@RequestMapping("/delivery-settings/mine")
public class DeliverySettingsController {

    private final DeliverySettingsService service;

    public DeliverySettingsController(DeliverySettingsService service) {
        this.service = service;
    }

    @GetMapping
    public Best4UResponse<DeliverySettingsResponse> get() {
        return Best4UResponse.ok(service.getMine());
    }

    @PutMapping
    public Best4UResponse<DeliverySettingsResponse> save(@Valid @RequestBody DeliverySettingsRequest request) {
        return Best4UResponse.ok("Delivery settings saved.", service.saveMine(request));
    }
}
