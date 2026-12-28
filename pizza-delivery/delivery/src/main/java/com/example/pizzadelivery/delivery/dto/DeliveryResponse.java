package com.example.pizzadelivery.delivery.dto;

import com.example.pizzadelivery.delivery.repository.DeliveryStatus;
import java.time.Instant;
import java.util.UUID;

public record DeliveryResponse(
        UUID orderId, long orderNumber, String address, DeliveryStatus status, Instant updatedAt) {
}
