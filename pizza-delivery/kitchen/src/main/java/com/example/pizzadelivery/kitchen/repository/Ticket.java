package com.example.pizzadelivery.kitchen.repository;

import com.example.pizzadelivery.kitchen.dto.TicketItem;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Ticket(
        UUID orderId,
        long orderNumber,
        List<TicketItem> items,
        boolean simulateRejection,
        TicketStatus status,
        Instant updatedAt) {
}
