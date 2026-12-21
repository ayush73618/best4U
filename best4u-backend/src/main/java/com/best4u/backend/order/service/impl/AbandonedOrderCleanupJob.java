package com.best4u.backend.order.service.impl;

import com.best4u.backend.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Checkout takes stock the moment an order is created. If the shopper never pays
 * (closes the tab, abandons the payment window) that stock must come back, otherwise
 * a handful of abandoned checkouts make an item permanently "sold out".
 * Orders still PENDING after 30 minutes are cancelled and restocked.
 *
 * Runs on every instance; the work is row-locked and idempotent, so two instances
 * doing it at once are safe (only the first one finds the order still PENDING).
 */
@Component
public class AbandonedOrderCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(AbandonedOrderCleanupJob.class);
    private final OrderService orders;

    public AbandonedOrderCleanupJob(OrderService orders) {
        this.orders = orders;
    }

    @Scheduled(fixedDelayString = "${best4u.orders.cleanup-interval-ms:300000}", initialDelayString = "60000")
    public void run() {
        try {
            orders.restockAbandonedOrders();
        } catch (RuntimeException e) {
            // A failed sweep must never stop the schedule; the next run retries.
            log.error("Abandoned-order cleanup failed", e);
        }
    }
}
