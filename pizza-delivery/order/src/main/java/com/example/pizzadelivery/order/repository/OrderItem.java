package com.example.pizzadelivery.order.repository;

public record OrderItem(String productCode, String name, int quantity, int unitPriceCents) {
}
