package com.best4u.backend.stats;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/** Read-only dashboard numbers for the seller and admin portals. */
@Service
@Transactional(readOnly = true)
public class StatsService {
    private final EntityManager em;

    public StatsService(EntityManager em) {
        this.em = em;
    }

    private long count(String jpql, Object... params) {
        var q = em.createQuery(jpql, Long.class);
        for (int i = 0; i < params.length; i++) q.setParameter(i + 1, params[i]);
        return q.getSingleResult();
    }

    private BigDecimal sum(String jpql, Object... params) {
        var q = em.createQuery(jpql, BigDecimal.class);
        for (int i = 0; i < params.length; i++) q.setParameter(i + 1, params[i]);
        BigDecimal v = q.getSingleResult();
        return v == null ? BigDecimal.ZERO : v;
    }

    public Map<String, Object> forSeller(Long sellerId) {
        Instant since = Instant.now().minus(30, ChronoUnit.DAYS);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("products", count("select count(p) from Product p where p.sellerId = ?1", sellerId));
        m.put("pendingProducts", count(
                "select count(p) from Product p where p.sellerId = ?1 and p.status = com.best4u.backend.product.entity.ProductStatus.PENDING_REVIEW", sellerId));
        m.put("lowStock", count("select count(p) from Product p where p.sellerId = ?1 and p.stockQuantity <= 5", sellerId));
        m.put("ordersToShip", count(
                "select count(distinct i.orderId) from OrderItem i, Order o where i.orderId = o.id and i.sellerId = ?1 and o.status = com.best4u.backend.order.entity.OrderStatus.PAID", sellerId));
        m.put("revenue30d", sum(
                "select sum(i.priceAtPurchase * i.quantity) from OrderItem i, Order o where i.orderId = o.id and i.sellerId = ?1 and o.createdAt >= ?2 and o.status in "
                        + "(com.best4u.backend.order.entity.OrderStatus.PAID, com.best4u.backend.order.entity.OrderStatus.SHIPPED, com.best4u.backend.order.entity.OrderStatus.DELIVERED)",
                sellerId, since));
        m.put("orders30d", count(
                "select count(distinct i.orderId) from OrderItem i, Order o where i.orderId = o.id and i.sellerId = ?1 and o.createdAt >= ?2 and o.status in "
                        + "(com.best4u.backend.order.entity.OrderStatus.PAID, com.best4u.backend.order.entity.OrderStatus.SHIPPED, com.best4u.backend.order.entity.OrderStatus.DELIVERED)",
                sellerId, since));
        return m;
    }

    public Map<String, Object> forAdmin() {
        Instant since = Instant.now().minus(30, ChronoUnit.DAYS);
        Instant today = Instant.now().truncatedTo(ChronoUnit.DAYS);
        String paid = "o.status in (com.best4u.backend.order.entity.OrderStatus.PAID, com.best4u.backend.order.entity.OrderStatus.SHIPPED, com.best4u.backend.order.entity.OrderStatus.DELIVERED)";
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pendingSellers", count(
                "select count(u) from User u where u.sellerStatus = com.best4u.backend.user.entity.SellerStatus.PENDING"));
        m.put("pendingProducts", count(
                "select count(p) from Product p where p.status = com.best4u.backend.product.entity.ProductStatus.PENDING_REVIEW"));
        m.put("ordersToday", count("select count(o) from Order o where o.createdAt >= ?1 and " + paid, today));
        m.put("ordersToShip", count("select count(o) from Order o where o.status = com.best4u.backend.order.entity.OrderStatus.PAID"));
        m.put("needsRefund", count("select count(o) from Order o where o.status = com.best4u.backend.order.entity.OrderStatus.REFUND_REQUIRED"));
        m.put("revenue30d", sum("select sum(o.totalAmount) from Order o where o.createdAt >= ?1 and " + paid, since));
        m.put("products", count("select count(p) from Product p where p.status = com.best4u.backend.product.entity.ProductStatus.APPROVED"));
        return m;
    }

}
