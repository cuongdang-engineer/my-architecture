package com.example.pizzadelivery.order.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID orderId,
        long orderNumber,
        OrderStatus status,
        String deliveryAddress,
        List<Item> items,
        int totalCents,
        List<TimelineEntry> timeline) {

    public record Item(String productCode, String name, int quantity, int unitPriceCents) {
    }

    public record TimelineEntry(String type, Instant occurredAt, String reason) {
    }
}
