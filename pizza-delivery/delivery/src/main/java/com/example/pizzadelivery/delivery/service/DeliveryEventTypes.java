package com.example.pizzadelivery.delivery.service;

final class DeliveryEventTypes {

    static final String ORDER_RECEIVED = "OrderReceived";
    static final String PAYMENT_FAILED = "PaymentFailed";
    static final String KITCHEN_REJECTED = "KitchenRejected";
    static final String PIZZA_PREPARED = "PizzaPrepared";
    static final String DELIVERY_STARTED = "DeliveryStarted";
    static final String ORDER_DELIVERED = "OrderDelivered";
    static final String DELIVERY_FAILED = "DeliveryFailed";

    private DeliveryEventTypes() {
    }
}
