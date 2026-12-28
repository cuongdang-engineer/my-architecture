package com.example.pizzadelivery.payment.listener;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.payment.service.PaymentService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private final PaymentService paymentService;

    OrderEventListener(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @KafkaListener(topics = "${pizza-delivery.events.topic}")
    void handleEvent(EventEnvelope event) {
        paymentService.handleEvent(event);
    }
}
