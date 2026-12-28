package com.example.pizzadelivery.events.service;

import com.example.pizzadelivery.events.config.EventSupportProperties;
import com.example.pizzadelivery.events.repository.OrderEventRepository;
import com.example.pizzadelivery.events.repository.OutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxRelayService {

    private final OutboxRepository outboxRepository;
    private final OrderEventRepository orderEventRepository;
    private final int batchSize;

    OutboxRelayService(
            OutboxRepository outboxRepository,
            OrderEventRepository orderEventRepository,
            EventSupportProperties eventSupportProperties) {
        this.outboxRepository = outboxRepository;
        this.orderEventRepository = orderEventRepository;
        this.batchSize = eventSupportProperties.relayBatchSize();
    }

    @Transactional
    public void relayEvents() {
        if (!outboxRepository.tryLockRelay()) {
            return;
        }
        for (var event : outboxRepository.findOldestEvents(batchSize)) {
            orderEventRepository.publishEvent(event.orderId(), event.payload());
            outboxRepository.deleteEvent(event.id());
        }
    }
}
