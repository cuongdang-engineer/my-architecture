package com.example.pizzadelivery.kitchen.service;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.events.repository.ProcessedEventRepository;
import com.example.pizzadelivery.events.service.OutboxService;
import com.example.pizzadelivery.kitchen.config.KitchenProperties;
import com.example.pizzadelivery.kitchen.dto.KitchenRejectedData;
import com.example.pizzadelivery.kitchen.dto.OrderReceivedData;
import com.example.pizzadelivery.kitchen.dto.SimulatedFailure;
import com.example.pizzadelivery.kitchen.dto.TicketResponse;
import com.example.pizzadelivery.kitchen.repository.Ticket;
import com.example.pizzadelivery.kitchen.repository.TicketRepository;
import com.example.pizzadelivery.kitchen.repository.TicketStatus;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TicketService {

    private static final String OUT_OF_DOUGH_REASON = "The kitchen ran out of dough";

    private final TicketRepository ticketRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxService outboxService;
    private final JsonMapper jsonMapper;
    private final KitchenProperties kitchenProperties;

    TicketService(
            TicketRepository ticketRepository,
            ProcessedEventRepository processedEventRepository,
            OutboxService outboxService,
            JsonMapper jsonMapper,
            KitchenProperties kitchenProperties) {
        this.ticketRepository = ticketRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxService = outboxService;
        this.jsonMapper = jsonMapper;
        this.kitchenProperties = kitchenProperties;
    }

    public TicketResponse getTicket(UUID orderId) {
        var ticket = ticketRepository.findTicket(orderId)
                .orElseThrow(() -> new KitchenException(KitchenErrorCode.TICKET_NOT_FOUND));
        return new TicketResponse(
                ticket.orderId(), ticket.orderNumber(), ticket.items(), ticket.status(), ticket.updatedAt());
    }

    @Transactional
    public void handleEvent(EventEnvelope event) {
        if (!processedEventRepository.saveIfAbsent(event.eventId())) {
            return;
        }
        var orderId = event.orderId();
        switch (event.type()) {
            case KitchenEventTypes.ORDER_RECEIVED ->
                    openTicket(orderId, jsonMapper.treeToValue(event.data(), OrderReceivedData.class));
            case KitchenEventTypes.PAYMENT_AUTHORIZED -> reviewTicket(orderId);
            case KitchenEventTypes.PAYMENT_FAILED -> cancelTicket(orderId);
            case KitchenEventTypes.DELIVERY_FAILED -> discardPizza(orderId);
            default -> { }
        }
    }

    private void openTicket(UUID orderId, OrderReceivedData order) {
        boolean simulateRejection = order.simulateFailure() == SimulatedFailure.KITCHEN;
        ticketRepository.saveTicketIfAbsent(
                orderId, order.orderNumber(), order.items(), simulateRejection, TicketStatus.WAITING_FOR_PAYMENT);
    }

    private void reviewTicket(UUID orderId) {
        boolean rejected = ticketRepository.findTicket(orderId).map(Ticket::simulateRejection).orElse(false);
        if (rejected) {
            rejectTicket(orderId);
        } else {
            acceptTicket(orderId);
        }
    }

    private void acceptTicket(UUID orderId) {
        if (ticketRepository.startStep(
                orderId, TicketStatus.WAITING_FOR_PAYMENT, TicketStatus.ACCEPTED, kitchenProperties.acceptedTime())) {
            outboxService.saveEvent(KitchenEventTypes.KITCHEN_ACCEPTED, orderId, Map.of());
        }
    }

    private void rejectTicket(UUID orderId) {
        if (ticketRepository.updateStatus(orderId, TicketStatus.WAITING_FOR_PAYMENT, TicketStatus.REJECTED)) {
            outboxService.saveEvent(
                    KitchenEventTypes.KITCHEN_REJECTED, orderId, new KitchenRejectedData(OUT_OF_DOUGH_REASON));
        }
    }

    private void cancelTicket(UUID orderId) {
        ticketRepository.updateStatus(orderId, TicketStatus.WAITING_FOR_PAYMENT, TicketStatus.CANCELLED);
    }

    private void discardPizza(UUID orderId) {
        if (ticketRepository.updateStatus(orderId, TicketStatus.PREPARED, TicketStatus.DISCARDED)) {
            outboxService.saveEvent(KitchenEventTypes.PIZZA_DISCARDED, orderId, Map.of());
        }
    }
}
