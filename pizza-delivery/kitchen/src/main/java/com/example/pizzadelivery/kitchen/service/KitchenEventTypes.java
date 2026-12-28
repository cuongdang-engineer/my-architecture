package com.example.pizzadelivery.kitchen.service;

final class KitchenEventTypes {

    static final String ORDER_RECEIVED = "OrderReceived";
    static final String PAYMENT_AUTHORIZED = "PaymentAuthorized";
    static final String PAYMENT_FAILED = "PaymentFailed";
    static final String DELIVERY_FAILED = "DeliveryFailed";
    static final String KITCHEN_ACCEPTED = "KitchenAccepted";
    static final String KITCHEN_REJECTED = "KitchenRejected";
    static final String PREPARATION_STARTED = "PreparationStarted";
    static final String PIZZA_PREPARED = "PizzaPrepared";
    static final String PIZZA_DISCARDED = "PizzaDiscarded";

    private KitchenEventTypes() {
    }
}
