package com.best4u.backend.admin.controller;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.order.entity.OrderStatus;
import com.best4u.backend.order.service.OrderService;
import org.springframework.web.bind.annotation.*;

// All /admin/** routes are already secured to ROLE_ADMIN in SecurityConfig.
@RestController
@RequestMapping("/admin/orders")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public Best4UResponse<org.springframework.data.domain.Page<com.best4u.backend.order.dto.OrderResponse>> list(
            @org.springframework.data.web.PageableDefault(size = 20) org.springframework.data.domain.Pageable pageable) {
        return Best4UResponse.ok(orderService.listAll(pageable));
    }

    @PostMapping("/{id}/refund")
    public Best4UResponse<Void> refund(@PathVariable Long id) {
        orderService.refund(id);
        return Best4UResponse.ok("Order refunded.", null);
    }

    @PutMapping("/{id}/ship")
    public Best4UResponse<Void> ship(@PathVariable Long id) {
        orderService.updateStatus(id, OrderStatus.SHIPPED);
        return Best4UResponse.ok("Order marked as shipped.", null);
    }

    @PutMapping("/{id}/deliver")
    public Best4UResponse<Void> deliver(@PathVariable Long id) {
        orderService.updateStatus(id, OrderStatus.DELIVERED);
        return Best4UResponse.ok("Order marked as delivered.", null);
    }
}