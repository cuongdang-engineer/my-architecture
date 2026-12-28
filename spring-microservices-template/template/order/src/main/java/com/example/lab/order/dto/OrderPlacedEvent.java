package com.example.lab.order.dto;

import java.util.UUID;

public record OrderPlacedEvent(UUID orderId, String productId, int quantity) {
}
