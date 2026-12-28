package com.example.pizzadelivery.delivery.dto;

public record OrderReceivedData(long orderNumber, String deliveryAddress, SimulatedFailure simulateFailure) {
}
