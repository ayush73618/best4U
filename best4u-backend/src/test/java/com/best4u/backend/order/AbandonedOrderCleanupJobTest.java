package com.best4u.backend.order;

import com.best4u.backend.order.service.OrderService;
import com.best4u.backend.order.service.impl.AbandonedOrderCleanupJob;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

class AbandonedOrderCleanupJobTest {
    @Test void sweepsAbandonedOrders() {
        OrderService orders = mock(OrderService.class);
        new AbandonedOrderCleanupJob(orders).run();
        verify(orders).restockAbandonedOrders();
    }
    @Test void aFailedSweepDoesNotKillTheSchedule() {
        OrderService orders = mock(OrderService.class);
        doThrow(new IllegalStateException("db down")).when(orders).restockAbandonedOrders();
        assertDoesNotThrow(() -> new AbandonedOrderCleanupJob(orders).run());
    }
}
