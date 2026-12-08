package dev.guseoh.shop.order;

import java.time.Instant;
import java.util.List;

record OrderResponse(long id, String customerName, String status, Instant createdAt, long totalPrice,
        List<Item> items) {

    record Item(long productId, String productName, int quantity, long unitPrice) {
    }

    static OrderResponse from(Order order) {
        List<Item> items = order.getItems().stream()
                .map(item -> new Item(item.getProduct().getId(), item.getProduct().getName(),
                        item.getQuantity(), item.getUnitPrice()))
                .toList();
        long total = items.stream().mapToLong(item -> item.unitPrice() * item.quantity()).sum();
        return new OrderResponse(order.getId(), order.getCustomer().getName(), order.getStatus(),
                order.getCreatedAt(), total, items);
    }
}
