package com.example.pizzadelivery.order.repository;

import java.time.Instant;

public record TimelineEntry(String eventType, Instant occurredAt, String reason) {
}
