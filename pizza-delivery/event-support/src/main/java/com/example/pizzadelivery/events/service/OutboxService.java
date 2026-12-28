package com.example.pizzadelivery.events.service;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.events.repository.OutboxRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class OutboxService {

    private final OutboxRepository outboxRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    OutboxService(OutboxRepository outboxRepository, JsonMapper jsonMapper, Clock clock) {
        this.outboxRepository = outboxRepository;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public EventEnvelope saveEvent(String type, UUID orderId, Object data) {
        var occurredAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var event = new EventEnvelope(UUID.randomUUID(), type, orderId, occurredAt, jsonMapper.valueToTree(data));
        outboxRepository.saveEvent(orderId, jsonMapper.writeValueAsString(event));
        return event;
    }
}
