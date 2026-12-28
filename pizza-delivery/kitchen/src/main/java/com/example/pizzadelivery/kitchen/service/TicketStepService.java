package com.example.pizzadelivery.kitchen.service;

import com.example.pizzadelivery.events.service.OutboxService;
import com.example.pizzadelivery.kitchen.config.KitchenProperties;
import com.example.pizzadelivery.kitchen.repository.TicketRepository;
import com.example.pizzadelivery.kitchen.repository.TicketStatus;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketStepService {

    private final TicketRepository ticketRepository;
    private final OutboxService outboxService;
    private final KitchenProperties kitchenProperties;

    TicketStepService(
            TicketRepository ticketRepository, OutboxService outboxService, KitchenProperties kitchenProperties) {
        this.ticketRepository = ticketRepository;
        this.outboxService = outboxService;
        this.kitchenProperties = kitchenProperties;
    }

    @Transactional
    public void completeDueSteps() {
        for (var ticket : ticketRepository.lockDueTickets(kitchenProperties.stepBatchSize())) {
            if (ticket.status() == TicketStatus.ACCEPTED) {
                startPreparation(ticket.orderId());
            } else {
                finishPreparation(ticket.orderId());
            }
        }
    }

    private void startPreparation(UUID orderId) {
        if (ticketRepository.startStep(
                orderId, TicketStatus.ACCEPTED, TicketStatus.PREPARING, kitchenProperties.preparationTime())) {
            outboxService.saveEvent(KitchenEventTypes.PREPARATION_STARTED, orderId, Map.of());
        }
    }

    private void finishPreparation(UUID orderId) {
        if (ticketRepository.updateStatus(orderId, TicketStatus.PREPARING, TicketStatus.PREPARED)) {
            outboxService.saveEvent(KitchenEventTypes.PIZZA_PREPARED, orderId, Map.of());
        }
    }
}
