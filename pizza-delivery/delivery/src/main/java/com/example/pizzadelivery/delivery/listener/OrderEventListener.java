package com.example.pizzadelivery.delivery.listener;

import com.example.pizzadelivery.delivery.service.DeliveryService;
import com.example.pizzadelivery.events.dto.EventEnvelope;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private final DeliveryService deliveryService;

    OrderEventListener(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @KafkaListener(topics = "${pizza-delivery.events.topic}")
    void handleEvent(EventEnvelope event) {
        deliveryService.handleEvent(event);
    }
}
