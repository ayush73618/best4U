package com.best4u.backend.admin.controller;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.coupon.dto.CouponRequest;
import com.best4u.backend.coupon.dto.CouponResponse;
import com.best4u.backend.coupon.service.CouponService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Store-wide coupons (no seller). All /admin/** routes are already secured
// to ROLE_ADMIN in SecurityConfig.
@RestController
@RequestMapping("/admin/coupons")
public class AdminCouponController {

    private final CouponService service;

    public AdminCouponController(CouponService service) {
        this.service = service;
    }

    @GetMapping
    public Best4UResponse<List<CouponResponse>> list() {
        return Best4UResponse.ok(service.list(null));
    }

    @PostMapping
    public Best4UResponse<CouponResponse> create(@Valid @RequestBody CouponRequest request) {
        return Best4UResponse.ok("Coupon created.", service.create(null, request));
    }

    @PutMapping("/{id}")
    public Best4UResponse<CouponResponse> update(@PathVariable Long id, @Valid @RequestBody CouponRequest request) {
        return Best4UResponse.ok("Coupon saved.", service.update(null, id, request));
    }

    @DeleteMapping("/{id}")
    public Best4UResponse<Void> delete(@PathVariable Long id) {
        service.delete(null, id);
        return Best4UResponse.ok("Coupon deleted.", null);
    }
}
