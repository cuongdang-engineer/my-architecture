package com.example.pizzadelivery.order.listener;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.order.service.OrderTimelineService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private final OrderTimelineService orderTimelineService;

    OrderEventListener(OrderTimelineService orderTimelineService) {
        this.orderTimelineService = orderTimelineService;
    }

    @KafkaListener(topics = "${pizza-delivery.events.topic}")
    void handleEvent(EventEnvelope event) {
        orderTimelineService.handleEvent(event);
    }
}
