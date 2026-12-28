package com.example.pizzadelivery.events.scheduler;

import com.example.pizzadelivery.events.service.OutboxRelayService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OutboxRelayScheduler {

    private final OutboxRelayService outboxRelayService;

    OutboxRelayScheduler(OutboxRelayService outboxRelayService) {
        this.outboxRelayService = outboxRelayService;
    }

    @Scheduled(fixedDelayString = "${pizza-delivery.events.relay-interval}")
    void relayEvents() {
        outboxRelayService.relayEvents();
    }
}
