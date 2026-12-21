package com.best4u.backend.order;

import com.best4u.backend.cart.repository.CartRepository;
import com.best4u.backend.common.ApiException;
import com.best4u.backend.coupon.repository.CouponRepository;
import com.best4u.backend.notification.service.NotificationService;
import com.best4u.backend.order.dto.PaymentVerificationRequest;
import com.best4u.backend.order.entity.Order;
import com.best4u.backend.order.entity.OrderItem;
import com.best4u.backend.order.entity.OrderStatus;
import com.best4u.backend.order.repository.OrderItemRepository;
import com.best4u.backend.order.repository.OrderRepository;
import com.best4u.backend.order.service.impl.OrderServiceImpl;
import com.best4u.backend.payment.service.RazorpayService;
import com.best4u.backend.pricing.OrderPricingService;
import com.best4u.backend.product.repository.ProductRepository;
import com.best4u.backend.product.repository.ProductVariantRepository;
import com.best4u.backend.security.AuthUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrderPaymentTest {
    final CartRepository carts = mock(CartRepository.class);
    final ProductRepository products = mock(ProductRepository.class);
    final OrderRepository orders = mock(OrderRepository.class);
    final OrderItemRepository items = mock(OrderItemRepository.class);
    final RazorpayService razorpay = mock(RazorpayService.class);
    final CouponRepository coupons = mock(CouponRepository.class);
    final com.best4u.backend.order.service.SellerOrderNotifier sellerNotifier =
            mock(com.best4u.backend.order.service.SellerOrderNotifier.class);
    final OrderServiceImpl service = new OrderServiceImpl(carts, products, orders, items, razorpay,
            mock(NotificationService.class), mock(OrderPricingService.class),
            mock(ProductVariantRepository.class), coupons,
            sellerNotifier, mock(com.best4u.backend.address.service.AddressService.class));

    Order order;
    MockedStatic<AuthUtil> auth;

    @BeforeEach
    void setUp() throws Exception {
        order = new Order();
        order.setUserId(7L);
        order.setCouponCode("SAVE");
        when(orders.findByRazorpayOrderId("rp_1")).thenReturn(Optional.of(order));
        when(orders.findByIdForUpdate(1L)).thenReturn(Optional.of(order));
        when(razorpay.verifySignature(any(), any(), any())).thenReturn(true);
        auth = mockStatic(AuthUtil.class);
        auth.when(AuthUtil::currentUserId).thenReturn(7L);
    }

    @AfterEach
    void tearDown() { auth.close(); }

    OrderStatus pay() {
        var request = new PaymentVerificationRequest();
        set(request, "razorpayOrderId", "rp_1");
        set(request, "razorpayPaymentId", "pay_1");
        set(request, "razorpaySignature", "sig");
        return service.verifyPayment(request);
    }

    static void set(Object target, String field, Object value) {
        org.springframework.test.util.ReflectionTestUtils.setField(target, field, value);
    }

    OrderItem item(long productId) {
        var i = new OrderItem();
        i.setProductId(productId);
        i.setQuantity(2);
        return i;
    }

    @Test
    void pendingOrderBecomesPaid() {
        assertEquals(OrderStatus.PAID, pay());
        verify(carts).deleteByUserId(7L);
        verify(sellerNotifier).newOrder(eq(order), any());
        verify(coupons).incrementUsed("SAVE");
    }

    @Test
    void browserThenWebhookSettlesOnce() {
        pay();
        service.markPaidFromWebhook("rp_1", "pay_1");
        verify(coupons, times(1)).incrementUsed("SAVE");
    }

    @Test
    void shippedOrderNeverGoesBackToPaid() {
        order.setStatus(OrderStatus.SHIPPED);
        assertEquals(OrderStatus.SHIPPED, pay());
    }

    @Test
    void someoneElsesOrderIsNotFound() {
        order.setUserId(99L);
        assertThrows(ApiException.class, this::pay);
        assertEquals(OrderStatus.PENDING, order.getStatus());
    }

    @Test
    void forgedSignatureChangesNothing() throws Exception {
        when(razorpay.verifySignature(any(), any(), any())).thenReturn(false);
        assertThrows(ApiException.class, this::pay);
        assertEquals(OrderStatus.PENDING, order.getStatus());
        verifyNoInteractions(carts, coupons);
    }

    @Test
    void paymentAfterCancellationReservesStockAgain() {
        order.setStatus(OrderStatus.CANCELLED);
        when(items.findByOrderId(any())).thenReturn(List.of(item(1)));
        when(products.decrementStockIfAvailable(1L, 2)).thenReturn(1);
        assertEquals(OrderStatus.PAID, pay());
    }

    @Test
    void paymentAfterSellOutNeedsRefundAndReturnsPartialStock() {
        order.setStatus(OrderStatus.CANCELLED);
        when(items.findByOrderId(any())).thenReturn(List.of(item(1), item(2)));
        when(products.decrementStockIfAvailable(1L, 2)).thenReturn(1);
        when(products.decrementStockIfAvailable(2L, 2)).thenReturn(0);
        assertEquals(OrderStatus.REFUND_REQUIRED, pay());
        assertEquals("pay_1", order.getRazorpayPaymentId());
        verify(products).incrementStock(1L, 2);
        verify(products, never()).incrementStock(eq(2L), anyInt());
        verifyNoInteractions(coupons);
    }

    @Test
    void webhookAlsoRecoversACancelledOrder() {
        order.setStatus(OrderStatus.CANCELLED);
        when(items.findByOrderId(any())).thenReturn(List.of(item(1)));
        when(products.decrementStockIfAvailable(1L, 2)).thenReturn(0);
        service.markPaidFromWebhook("rp_1", "pay_1");
        assertEquals(OrderStatus.REFUND_REQUIRED, order.getStatus());
    }

    @Test
    void refundingAPaidOrderRestocks() throws Exception {
        order.setStatus(OrderStatus.PAID);
        order.setRazorpayPaymentId("pay_1");
        when(items.findByOrderId(any())).thenReturn(List.of(item(1)));
        service.refund(1L);
        verify(razorpay).refund("pay_1");
        verify(products).incrementStock(1L, 2);
        assertEquals(OrderStatus.REFUNDED, order.getStatus());
    }

    @Test
    void refundingAnUnreservedOrderDoesNotRestock() {
        order.setStatus(OrderStatus.REFUND_REQUIRED);
        service.refund(1L);
        verify(products, never()).incrementStock(anyLong(), anyInt());
    }

    @Test
    void failedRazorpayRefundChangesNothing() throws Exception {
        order.setStatus(OrderStatus.PAID);
        doThrow(new RuntimeException("down")).when(razorpay).refund(any());
        assertThrows(ApiException.class, () -> service.refund(1L));
        assertEquals(OrderStatus.PAID, order.getStatus());
    }

    @Test
    void shippedOrderCannotBeRefundedHere() {
        order.setStatus(OrderStatus.SHIPPED);
        assertThrows(ApiException.class, () -> service.refund(1L));
    }
}
