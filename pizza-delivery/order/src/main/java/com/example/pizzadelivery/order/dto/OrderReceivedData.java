package com.example.pizzadelivery.order.dto;

import java.util.List;

public record OrderReceivedData(
        long orderNumber,
        List<Item> items,
        int totalCents,
        String deliveryAddress,
        SimulatedFailure simulateFailure) {

    public record Item(String productCode, String name, int quantity) {
    }
}
