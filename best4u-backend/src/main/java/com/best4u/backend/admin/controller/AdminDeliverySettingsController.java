package com.best4u.backend.admin.controller;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.delivery.dto.DeliverySettingsRequest;
import com.best4u.backend.delivery.dto.DeliverySettingsResponse;
import com.best4u.backend.delivery.service.DeliverySettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

// Store-wide default used for products that have no seller.
// All /admin/** routes are already secured to ROLE_ADMIN in SecurityConfig.
@RestController
@RequestMapping("/admin/delivery-settings/default")
public class AdminDeliverySettingsController {

    private final DeliverySettingsService service;

    public AdminDeliverySettingsController(DeliverySettingsService service) {
        this.service = service;
    }

    @GetMapping
    public Best4UResponse<DeliverySettingsResponse> get() {
        return Best4UResponse.ok(service.getDefault());
    }

    @PutMapping
    public Best4UResponse<DeliverySettingsResponse> save(@Valid @RequestBody DeliverySettingsRequest request) {
        return Best4UResponse.ok("Default delivery settings saved.", service.saveDefault(request));
    }
}
