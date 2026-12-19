package com.best4u.backend.order.repository;

import com.best4u.backend.order.entity.Order;
import com.best4u.backend.order.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Page<Order> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    Page<Order> findAllByOrderByCreatedAtDesc(Pageable pageable);
    // Paid-or-later orders that contain at least one of this seller's products.
    @Query("select o from Order o where o.status in :statuses and o.id in "
            + "(select i.orderId from OrderItem i where i.sellerId = :sellerId) order by o.createdAt desc")
    Page<Order> findForSeller(Long sellerId, java.util.Collection<OrderStatus> statuses, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findByRazorpayOrderId(String razorpayOrderId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Order> findByUserIdAndStatus(Long userId, OrderStatus status);

    // Finds orders that have sat in a given status since before the cutoff -
    // used to find PENDING orders old enough to assume abandoned.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Order> findByStatusAndCreatedAtBefore(OrderStatus status, Instant cutoff);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(Long id);
}
