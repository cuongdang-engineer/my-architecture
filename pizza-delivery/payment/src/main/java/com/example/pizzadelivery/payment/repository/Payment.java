package com.example.pizzadelivery.payment.repository;

import java.time.Instant;
import java.util.UUID;

public record Payment(UUID orderId, PaymentStatus status, int amountCents, Instant updatedAt) {
}
