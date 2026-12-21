package com.best4u.backend.order.service.impl;

import java.math.BigDecimal;

import com.best4u.backend.cart.entity.CartItem;
import com.best4u.backend.cart.repository.CartRepository;
import com.best4u.backend.common.ApiException;
import com.best4u.backend.coupon.repository.CouponRepository;
import com.best4u.backend.pricing.OrderPricingService;
import com.best4u.backend.product.entity.ProductVariant;
import com.best4u.backend.product.repository.ProductVariantRepository;
import com.best4u.backend.notification.service.NotificationService;
import com.best4u.backend.order.dto.CheckoutResponse;
import com.best4u.backend.order.dto.OrderMapper;
import com.best4u.backend.order.dto.OrderResponse;
import com.best4u.backend.order.dto.PaymentVerificationRequest;
import com.best4u.backend.order.entity.Order;
import com.best4u.backend.order.entity.OrderItem;
import com.best4u.backend.order.service.SellerOrderNotifier;
import com.best4u.backend.order.entity.OrderStatus;
import com.best4u.backend.order.repository.OrderItemRepository;
import com.best4u.backend.order.repository.OrderRepository;
import com.best4u.backend.order.service.OrderService;
import com.best4u.backend.payment.service.RazorpayService;
import com.best4u.backend.product.entity.Product;
import com.best4u.backend.product.repository.ProductRepository;
import com.best4u.backend.security.AuthUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class OrderServiceImpl implements OrderService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final RazorpayService razorpayService;
    private final NotificationService notificationService;
    private final OrderPricingService orderPricingService;
    private final ProductVariantRepository variantRepository;
    private final CouponRepository couponRepository;
    private final SellerOrderNotifier sellerNotifier;
    private final com.best4u.backend.address.service.AddressService addressService;

    public OrderServiceImpl(CartRepository cartRepository, ProductRepository productRepository,
                             OrderRepository orderRepository, OrderItemRepository orderItemRepository,
                             RazorpayService razorpayService,NotificationService notificationService,
                             OrderPricingService orderPricingService,
                             ProductVariantRepository variantRepository,
                             CouponRepository couponRepository,
                             SellerOrderNotifier sellerNotifier,
                             com.best4u.backend.address.service.AddressService addressService) {
        this.addressService = addressService;
        this.sellerNotifier = sellerNotifier;
        this.orderPricingService = orderPricingService;
        this.variantRepository = variantRepository;
        this.couponRepository = couponRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.razorpayService = razorpayService;
        this.notificationService= notificationService;
    }

    @Override
    @Transactional
    public CheckoutResponse checkout(String couponCode, Long addressId) {
        Long userId = AuthUtil.currentUserId();
        // Validated up front: no address, no order (and nothing is reserved).
        var shipTo = addressService.snapshotFor(userId, addressId);
        List<CartItem> cartItems = cartRepository.findByUserId(userId);

        // A retry (refresh, cancelled payment) must not leave a second
        // stock-holding order behind: release the user's unpaid orders first.
        cancelAndRestock(orderRepository.findByUserIdAndStatus(userId, OrderStatus.PENDING));

        if (cartItems.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Your cart is empty.");
        }

        // Priced first, with the exact calculation the cart screen uses, so
        // the charge matches what the customer saw. A coupon that no longer
        // works fails here, before anything is created or stock is taken.
        var priced = orderPricingService.priceCart(cartItems, couponCode, true);
        var pricing = priced.summary();
        BigDecimal total = pricing.total();

        Order order = new Order();
        order.setUserId(userId);
        order.setStatus(OrderStatus.PENDING);
        order.setTotalAmount(BigDecimal.ZERO);
        order.setShipName(shipTo.getFullName());
        order.setShipPhone(shipTo.getPhone());
        order.setShipLine1(shipTo.getLine1());
        order.setShipLine2(shipTo.getLine2());
        order.setShipCity(shipTo.getCity());
        order.setShipState(shipTo.getState());
        order.setShipPincode(shipTo.getPincode());
        order = orderRepository.save(order);

        List<OrderItem> orderItems = new ArrayList<>();

        for (var line : priced.lines()) {
            Product product = line.product();
            ProductVariant variant = line.variant();

            int updated = variant != null
                    ? variantRepository.decrementStockIfAvailable(variant.getId(), line.quantity())
                    : productRepository.decrementStockIfAvailable(product.getId(), line.quantity());
            if (updated == 0) {
                String label = variant != null ? product.getName() + " (" + variant.getName() + ")" : product.getName();
                throw new ApiException(HttpStatus.CONFLICT,
                        "\"" + label + "\" doesn't have enough stock left. Please update your cart.");
            }

            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setProductId(product.getId());
            orderItem.setVariantId(variant == null ? null : variant.getId());
            orderItem.setVariantName(variant == null ? null : variant.getName());
            orderItem.setQuantity(line.quantity());
            orderItem.setPriceAtPurchase(line.unitPrice());
            orderItem.setTaxAmount(line.taxAmount());
            orderItem.setProductName(product.getName());
            orderItem.setSellerId(product.getSellerId());
            orderItem.setImageUrl(
            	    product.getImageUrls().isEmpty() ? null : product.getImageUrls().get(0)
            	);
            orderItems.add(orderItem);
        }

        orderItemRepository.saveAll(orderItems);
        order.setSubtotal(pricing.subtotal());
        order.setDiscountAmount(pricing.discount());
        order.setTaxAmount(pricing.tax());
        order.setCouponCode(pricing.couponCode());
        order.setDeliveryFee(pricing.deliveryFee());
        order.setEtaMinDays(pricing.etaMinDays());
        order.setEtaMaxDays(pricing.etaMaxDays());
        order.setTotalAmount(total);
        orderRepository.save(order);
        // The cart is cleared only once payment is verified (see verifyPayment),
        // so a cancelled payment leaves the cart intact.

        try {
            var razorpayOrder = razorpayService.createOrder(total, "order_" + order.getId());
            order.setRazorpayOrderId(razorpayOrder.get("id"));
            orderRepository.save(order);

            return CheckoutResponse.builder()
                    .orderId(order.getId())
                    .razorpayOrderId(razorpayOrder.get("id"))
                    .razorpayKeyId(razorpayService.publicKeyId())
                    .amount(total)
                    .build();
        } catch (Exception e) {
            // Throwing rolls the whole transaction back (order, stock), which is what we want.
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not initiate payment. Please try again.");
        }
    }

    private void cancelAndRestock(List<Order> orders) {
        for (Order candidate : orders) {
            // Re-read with a row lock: another instance, or the shopper paying right now, may have
            // changed this order since the list was loaded. Only a still-PENDING order is cancelled,
            // and its stock is returned exactly once.
            Order order = orderRepository.findByIdForUpdate(candidate.getId()).orElse(null);
            if (order == null || order.getStatus() != OrderStatus.PENDING) continue;
            for (OrderItem item : orderItemRepository.findByOrderId(order.getId())) {
                if (item.getVariantId() != null) {
                    variantRepository.incrementStock(item.getVariantId(), item.getQuantity());
                } else {
                    productRepository.incrementStock(item.getProductId(), item.getQuantity());
                }
            }
            order.setStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
        }
    }

    @Override
    @Transactional
    public OrderStatus verifyPayment(PaymentVerificationRequest request) {
        Order order = orderRepository.findByRazorpayOrderId(request.getRazorpayOrderId())
                .filter(o -> o.getUserId().equals(AuthUtil.currentUserId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found."));

        boolean valid;
        try {
            valid = razorpayService.verifySignature(
                    request.getRazorpayOrderId(), request.getRazorpayPaymentId(), request.getRazorpaySignature());
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment verification failed.");
        }
        // Rejected without changing the order: a forged signature must not be able to touch it.
        if (!valid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Payment verification failed.");
        }
        return settle(order, request.getRazorpayPaymentId());
    }

    @Override
    @Transactional
    public void markPaidFromWebhook(String razorpayOrderId, String razorpayPaymentId) {
        orderRepository.findByRazorpayOrderId(razorpayOrderId)
                .ifPresent(order -> settle(order, razorpayPaymentId));
    }

    /**
     * Applies a payment that is known to be genuine. The order row is locked by
     * the caller's query, so the browser callback and the webhook take turns.
     */
    private OrderStatus settle(Order order, String paymentId) {
        switch (order.getStatus()) {
            case PENDING -> markPaid(order, paymentId);
            case CANCELLED, FAILED -> {
                // Paid after we had released the stock. Take it back if it is still there.
                if (reserveAgain(order)) {
                    markPaid(order, paymentId);
                } else {
                    order.setStatus(OrderStatus.REFUND_REQUIRED);
                    order.setRazorpayPaymentId(paymentId);
                    orderRepository.save(order);
                    notificationService.create(order.getUserId(), OrderStatus.REFUND_REQUIRED.name(),
                            "We received your payment for order #" + order.getId()
                                    + " but the items just sold out. You will be refunded.", "/shop/orders");
                }
            }
            default -> { } // already settled: repeat calls change nothing
        }
        return order.getStatus();
    }

    // All or nothing: if any line is short, the lines already taken are put back.
    private boolean reserveAgain(Order order) {
        List<OrderItem> taken = new ArrayList<>();
        for (OrderItem item : orderItemRepository.findByOrderId(order.getId())) {
            int updated = item.getVariantId() != null
                    ? variantRepository.decrementStockIfAvailable(item.getVariantId(), item.getQuantity())
                    : productRepository.decrementStockIfAvailable(item.getProductId(), item.getQuantity());
            if (updated == 0) {
                taken.forEach(this::restock);
                return false;
            }
            taken.add(item);
        }
        return true;
    }

    private void restock(OrderItem item) {
        if (item.getVariantId() != null) {
            variantRepository.incrementStock(item.getVariantId(), item.getQuantity());
        } else {
            productRepository.incrementStock(item.getProductId(), item.getQuantity());
        }
    }

    private void markPaid(Order order, String paymentId) {
        order.setStatus(OrderStatus.PAID);
        order.setRazorpayPaymentId(paymentId);
        orderRepository.save(order);
        cartRepository.deleteByUserId(order.getUserId());
        // A coupon counts as used once the payment succeeds.
        if (order.getCouponCode() != null) {
            couponRepository.incrementUsed(order.getCouponCode());
        }
        sellerNotifier.newOrder(order, orderItemRepository.findByOrderId(order.getId()));
    }

    @Override
    @Transactional
    public void refund(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found."));
        OrderStatus before = order.getStatus();
        if (before != OrderStatus.PAID && before != OrderStatus.REFUND_REQUIRED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "An order in status " + before + " cannot be refunded here.");
        }
        try {
            razorpayService.refund(order.getRazorpayPaymentId());
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Razorpay did not accept the refund. Nothing was changed.");
        }
        // A paid order still holds its stock; a REFUND_REQUIRED one never got it.
        if (before == OrderStatus.PAID) {
            orderItemRepository.findByOrderId(order.getId()).forEach(this::restock);
        }
        order.setStatus(OrderStatus.REFUNDED);
        orderRepository.save(order);
        notificationService.create(order.getUserId(), OrderStatus.REFUNDED.name(),
                "Your order #" + order.getId() + " has been refunded.", "/shop/orders");
    }

    @Override
    public Page<OrderResponse> listMine(Pageable pageable) {
        Long userId = AuthUtil.currentUserId();
        return toResponses(orderRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable));
    }

    @Override
    public Page<OrderResponse> listAll(Pageable pageable) {
        return toResponses(orderRepository.findAllByOrderByCreatedAtDesc(pageable));
    }

    private static final java.util.List<OrderStatus> SELLER_VISIBLE = java.util.List.of(
            OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED,
            OrderStatus.REFUND_REQUIRED, OrderStatus.REFUNDED);

    @Override
    public Page<OrderResponse> listForSeller(Pageable pageable) {
        Long sellerId = AuthUtil.currentUserId();
        Page<Order> page = orderRepository.findForSeller(sellerId, SELLER_VISIBLE, pageable);
        var mine = orderItemRepository.findByOrderIdIn(page.map(Order::getId).getContent()).stream()
                .filter(i -> sellerId.equals(i.getSellerId()))
                .collect(java.util.stream.Collectors.groupingBy(OrderItem::getOrderId));
        return page.map(o -> OrderMapper.toResponse(o, mine.getOrDefault(o.getId(), List.of())));
    }

    @Override
    @Transactional
    public void updateStatusAsSeller(Long orderId, OrderStatus newStatus) {
        Long sellerId = AuthUtil.currentUserId();
        List<OrderItem> lines = orderItemRepository.findByOrderId(orderId);
        if (lines.stream().noneMatch(i -> sellerId.equals(i.getSellerId()))) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Order not found.");
        }
        if (lines.stream().anyMatch(i -> !sellerId.equals(i.getSellerId()))) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This order also contains another seller's items, so Best4U support will ship it.");
        }
        updateStatus(orderId, newStatus);
    }

    // One items query for the whole page instead of one per order.
    private Page<OrderResponse> toResponses(Page<Order> orders) {
        var itemsByOrder = orderItemRepository
                .findByOrderIdIn(orders.map(Order::getId).getContent())
                .stream()
                .collect(java.util.stream.Collectors.groupingBy(OrderItem::getOrderId));
        return orders.map(o -> OrderMapper.toResponse(o, itemsByOrder.getOrDefault(o.getId(), List.of())));
    }

    @Override
    public OrderResponse getMine(Long orderId) {
        Long userId = AuthUtil.currentUserId();
        Order order = orderRepository.findById(orderId)
                .filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found."));
        return OrderMapper.toResponse(order, orderItemRepository.findByOrderId(order.getId()));
    }

    @Override
    @Transactional
    public void restockAbandonedOrders() {
        Instant cutoff = Instant.now().minus(30, ChronoUnit.MINUTES);
        List<Order> abandoned = orderRepository.findByStatusAndCreatedAtBefore(OrderStatus.PENDING, cutoff);

        cancelAndRestock(abandoned);
    }
    
    @Override
    @Transactional
    public void updateStatus(Long orderId, OrderStatus newStatus) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Order not found."));

        // Guard against invalid transitions. PAID is the only status
        // an admin should be advancing from — you can't ship something
        // that was never paid for or was already delivered.
        boolean validTransition = switch (order.getStatus()) {
            case PAID -> newStatus == OrderStatus.SHIPPED;
            case SHIPPED -> newStatus == OrderStatus.DELIVERED;
            default -> false;
        };

        if (!validTransition) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Cannot move an order from " + order.getStatus()
                            + " to " + newStatus + ".");
        }

        order.setStatus(newStatus);
        orderRepository.save(order);
        String message = newStatus == OrderStatus.SHIPPED
                ? "Your order #" + order.getId() + " has been shipped!"
                : "Your order #" + order.getId() + " has been delivered!";
        notificationService.create(order.getUserId(), newStatus.name(), message, "/shop/orders");
    }
}