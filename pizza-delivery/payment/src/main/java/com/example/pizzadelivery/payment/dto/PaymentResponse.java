package com.example.pizzadelivery.payment.dto;

import com.example.pizzadelivery.payment.repository.PaymentStatus;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(UUID orderId, PaymentStatus status, int amountCents, Instant updatedAt) {
}
