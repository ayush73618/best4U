package com.best4u.backend.coupon.controller;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.coupon.dto.CouponRequest;
import com.best4u.backend.coupon.dto.CouponResponse;
import com.best4u.backend.coupon.service.CouponService;
import com.best4u.backend.security.AuthUtil;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// A seller's own coupons. Restricted to ROLE_SELLER in SecurityConfig.
@RestController
@RequestMapping("/coupons/mine")
public class CouponController {

    private final CouponService service;

    public CouponController(CouponService service) {
        this.service = service;
    }

    @GetMapping
    public Best4UResponse<List<CouponResponse>> list() {
        return Best4UResponse.ok(service.list(AuthUtil.currentUserId()));
    }

    @PostMapping
    public Best4UResponse<CouponResponse> create(@Valid @RequestBody CouponRequest request) {
        return Best4UResponse.ok("Coupon created.", service.create(AuthUtil.currentUserId(), request));
    }

    @PutMapping("/{id}")
    public Best4UResponse<CouponResponse> update(@PathVariable Long id, @Valid @RequestBody CouponRequest request) {
        return Best4UResponse.ok("Coupon saved.", service.update(AuthUtil.currentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public Best4UResponse<Void> delete(@PathVariable Long id) {
        service.delete(AuthUtil.currentUserId(), id);
        return Best4UResponse.ok("Coupon deleted.", null);
    }
}
