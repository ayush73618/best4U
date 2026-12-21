package com.best4u.backend.order.service;

import com.best4u.backend.order.dto.CheckoutResponse;
import com.best4u.backend.order.dto.OrderResponse;
import com.best4u.backend.order.dto.PaymentVerificationRequest;
import com.best4u.backend.order.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OrderService {
    // couponCode is optional; an invalid one fails the checkout.
    CheckoutResponse checkout(String couponCode, Long addressId);
    // Returns the resulting status: PAID, or REFUND_REQUIRED if the items sold out meanwhile.
    OrderStatus verifyPayment(PaymentVerificationRequest request);

    // Admin-only: full refund through Razorpay.
    void refund(Long orderId);
    Page<OrderResponse> listMine(Pageable pageable);
    // One of the current user's orders; 404 if it does not exist or is not theirs.
    OrderResponse getMine(Long orderId);
    void restockAbandonedOrders();

    // Admin-only: every order, newest first.
    Page<OrderResponse> listAll(Pageable pageable);

    // Called by the signed Razorpay webhook; idempotent.
    void markPaidFromWebhook(String razorpayOrderId, String razorpayPaymentId);

    // Admin-only: move an order through the fulfillment state machine.
    // Only valid transitions are allowed (see impl).
    void updateStatus(Long orderId, OrderStatus newStatus);

    // Seller-only: paid orders containing the current seller's products, showing only their lines.
    Page<OrderResponse> listForSeller(Pageable pageable);

    // Seller-only: same transitions as updateStatus, allowed only when every line is theirs.
    void updateStatusAsSeller(Long orderId, OrderStatus newStatus);
}