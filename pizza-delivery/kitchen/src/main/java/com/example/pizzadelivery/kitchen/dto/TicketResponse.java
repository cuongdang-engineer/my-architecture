package com.example.pizzadelivery.kitchen.dto;

import com.example.pizzadelivery.kitchen.repository.TicketStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TicketResponse(
        UUID orderId, long orderNumber, List<TicketItem> items, TicketStatus status, Instant updatedAt) {
}
