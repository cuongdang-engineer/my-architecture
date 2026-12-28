package com.example.pizzadelivery.delivery.repository;

import java.time.Instant;
import java.util.UUID;

public record Delivery(
        UUID orderId,
        long orderNumber,
        String address,
        boolean simulateAbsence,
        DeliveryStatus status,
        Instant updatedAt) {
}
