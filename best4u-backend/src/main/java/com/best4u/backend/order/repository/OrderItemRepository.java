// repository/OrderItemRepository.java
package com.best4u.backend.order.repository;

import com.best4u.backend.order.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrderId(Long orderId);
    List<OrderItem> findByOrderIdIn(java.util.Collection<Long> orderIds);
}