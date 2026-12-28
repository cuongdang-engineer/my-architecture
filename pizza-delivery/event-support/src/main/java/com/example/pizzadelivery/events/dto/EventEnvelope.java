package com.example.pizzadelivery.events.dto;

import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record EventEnvelope(UUID eventId, String type, UUID orderId, Instant occurredAt, JsonNode data) {
}
