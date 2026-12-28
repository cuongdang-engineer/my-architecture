package com.example.pizzadelivery.order.service;

final class OrderEventTypes {

    static final String ORDER_RECEIVED = "OrderReceived";
    static final String PAYMENT_AUTHORIZED = "PaymentAuthorized";
    static final String PAYMENT_FAILED = "PaymentFailed";
    static final String PAYMENT_REFUNDED = "PaymentRefunded";
    static final String KITCHEN_ACCEPTED = "KitchenAccepted";
    static final String KITCHEN_REJECTED = "KitchenRejected";
    static final String PREPARATION_STARTED = "PreparationStarted";
    static final String PIZZA_PREPARED = "PizzaPrepared";
    static final String PIZZA_DISCARDED = "PizzaDiscarded";
    static final String DELIVERY_STARTED = "DeliveryStarted";
    static final String DELIVERY_FAILED = "DeliveryFailed";
    static final String ORDER_DELIVERED = "OrderDelivered";

    private OrderEventTypes() {
    }
}
