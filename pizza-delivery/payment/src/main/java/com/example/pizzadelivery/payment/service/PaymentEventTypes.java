package com.example.pizzadelivery.payment.service;

final class PaymentEventTypes {

    static final String ORDER_RECEIVED = "OrderReceived";
    static final String KITCHEN_REJECTED = "KitchenRejected";
    static final String DELIVERY_FAILED = "DeliveryFailed";
    static final String PAYMENT_AUTHORIZED = "PaymentAuthorized";
    static final String PAYMENT_FAILED = "PaymentFailed";
    static final String PAYMENT_REFUNDED = "PaymentRefunded";

    private PaymentEventTypes() {
    }
}
