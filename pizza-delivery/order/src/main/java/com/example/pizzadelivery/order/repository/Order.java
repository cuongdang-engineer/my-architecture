package com.example.pizzadelivery.order.repository;

import java.util.UUID;

public record Order(UUID orderId, long orderNumber, String deliveryAddress, int totalCents) {
}
