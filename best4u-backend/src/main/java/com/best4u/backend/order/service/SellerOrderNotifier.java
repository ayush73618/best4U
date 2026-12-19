package com.best4u.backend.order.service;

import com.best4u.backend.mail.MailService;
import com.best4u.backend.notification.service.NotificationService;
import com.best4u.backend.order.entity.Order;
import com.best4u.backend.order.entity.OrderItem;
import com.best4u.backend.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Tells each seller (bell + email) when a paid order contains their products. */
@Component
public class SellerOrderNotifier {
    private static final Logger log = LoggerFactory.getLogger(SellerOrderNotifier.class);

    private final NotificationService notifications;
    private final MailService mail;
    private final UserRepository users;

    public SellerOrderNotifier(NotificationService notifications, MailService mail, UserRepository users) {
        this.notifications = notifications;
        this.mail = mail;
        this.users = users;
    }

    public void newOrder(Order order, List<OrderItem> items) {
        Map<Long, List<OrderItem>> bySeller = items.stream()
                .filter(i -> i.getSellerId() != null)
                .collect(Collectors.groupingBy(OrderItem::getSellerId));
        bySeller.forEach((sellerId, lines) -> {
            int units = lines.stream().mapToInt(OrderItem::getQuantity).sum();
            String summary = lines.stream()
                    .map(i -> i.getQuantity() + " x " + i.getProductName()
                            + (i.getVariantName() != null ? " (" + i.getVariantName() + ")" : ""))
                    .collect(Collectors.joining(", "));
            try {
                notifications.create(sellerId, "NEW_ORDER",
                        "New order #" + order.getId() + ": " + units + " item(s) - " + summary, "/seller/orders");
                users.findById(sellerId).ifPresent(seller -> mail.send(seller.getEmail(),
                        "New Best4U order #" + order.getId(),
                        "Hi " + seller.getFirstName() + ",\n\nYou have a new paid order #" + order.getId() + ":\n"
                                + summary + "\n\nOpen your seller portal to see it: /seller/orders\n\n- Best4U"));
            } catch (RuntimeException e) {
                // A notification or mail outage must never undo a successful payment.
                log.warn("Could not notify seller {} about order {}: {}", sellerId, order.getId(), e.toString());
            }
        });
    }
}
