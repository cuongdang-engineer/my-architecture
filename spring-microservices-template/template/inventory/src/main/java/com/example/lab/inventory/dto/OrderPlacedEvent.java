package com.example.lab.inventory.dto;

import java.util.UUID;

public record OrderPlacedEvent(UUID orderId, String productId, int quantity) {
}
