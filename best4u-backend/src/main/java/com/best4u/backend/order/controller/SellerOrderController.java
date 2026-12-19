package com.best4u.backend.order.controller;

import com.best4u.backend.common.Best4UResponse;
import com.best4u.backend.order.dto.OrderResponse;
import com.best4u.backend.order.entity.OrderStatus;
import com.best4u.backend.order.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

// Restricted to ROLE_SELLER in SecurityConfig. A seller only ever sees their own lines.
@RestController
@RequestMapping("/seller/orders")
public class SellerOrderController {
    private final OrderService orderService;

    public SellerOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public Best4UResponse<Page<OrderResponse>> list(@PageableDefault(size = 20) Pageable pageable) {
        return Best4UResponse.ok(orderService.listForSeller(pageable));
    }

    @PutMapping("/{id}/ship")
    public Best4UResponse<Void> ship(@PathVariable Long id) {
        orderService.updateStatusAsSeller(id, OrderStatus.SHIPPED);
        return Best4UResponse.ok("Order marked as shipped.", null);
    }

    @PutMapping("/{id}/deliver")
    public Best4UResponse<Void> deliver(@PathVariable Long id) {
        orderService.updateStatusAsSeller(id, OrderStatus.DELIVERED);
        return Best4UResponse.ok("Order marked as delivered.", null);
    }
}
