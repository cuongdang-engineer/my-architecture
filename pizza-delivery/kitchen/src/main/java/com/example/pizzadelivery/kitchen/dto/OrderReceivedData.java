package com.example.pizzadelivery.kitchen.dto;

import java.util.List;

public record OrderReceivedData(long orderNumber, List<TicketItem> items, SimulatedFailure simulateFailure) {
}
