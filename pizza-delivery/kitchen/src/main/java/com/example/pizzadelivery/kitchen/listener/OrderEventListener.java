package com.example.pizzadelivery.kitchen.listener;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.kitchen.service.TicketService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private final TicketService ticketService;

    OrderEventListener(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @KafkaListener(topics = "${pizza-delivery.events.topic}")
    void handleEvent(EventEnvelope event) {
        ticketService.handleEvent(event);
    }
}
