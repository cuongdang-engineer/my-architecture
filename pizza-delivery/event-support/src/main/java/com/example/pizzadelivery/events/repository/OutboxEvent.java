package com.example.pizzadelivery.events.repository;

import java.util.UUID;

public record OutboxEvent(long id, UUID orderId, String payload) {
}
