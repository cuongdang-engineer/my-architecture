package com.example.pizzadelivery.order.service;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.events.repository.ProcessedEventRepository;
import com.example.pizzadelivery.order.dto.FailureData;
import com.example.pizzadelivery.order.repository.OrderRepository;
import com.example.pizzadelivery.order.repository.OrderTimelineRepository;
import com.example.pizzadelivery.order.repository.TimelineEntry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class OrderTimelineService {

    private final ProcessedEventRepository processedEventRepository;
    private final OrderRepository orderRepository;
    private final OrderTimelineRepository orderTimelineRepository;
    private final JsonMapper jsonMapper;

    OrderTimelineService(
            ProcessedEventRepository processedEventRepository,
            OrderRepository orderRepository,
            OrderTimelineRepository orderTimelineRepository,
            JsonMapper jsonMapper) {
        this.processedEventRepository = processedEventRepository;
        this.orderRepository = orderRepository;
        this.orderTimelineRepository = orderTimelineRepository;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public void handleEvent(EventEnvelope event) {
        if (!processedEventRepository.saveIfAbsent(event.eventId())) {
            return;
        }
        switch (event.type()) {
            case OrderEventTypes.PAYMENT_AUTHORIZED,
                    OrderEventTypes.PAYMENT_REFUNDED,
                    OrderEventTypes.KITCHEN_ACCEPTED,
                    OrderEventTypes.PREPARATION_STARTED,
                    OrderEventTypes.PIZZA_PREPARED,
                    OrderEventTypes.PIZZA_DISCARDED,
                    OrderEventTypes.DELIVERY_STARTED,
                    OrderEventTypes.ORDER_DELIVERED -> addEntry(event, null);
            case OrderEventTypes.PAYMENT_FAILED,
                    OrderEventTypes.KITCHEN_REJECTED,
                    OrderEventTypes.DELIVERY_FAILED -> addEntry(event, readReason(event));
            default -> {
            }
        }
    }

    private void addEntry(EventEnvelope event, String reason) {
        var orderId = event.orderId();
        if (!orderRepository.lockOrder(orderId)) {
            return;
        }
        var progress = OrderProgress.fromTimeline(orderTimelineRepository.findEntries(orderId));
        if (progress.acceptsEvent(event.type())) {
            var entry = new TimelineEntry(event.type(), event.occurredAt(), reason);
            orderTimelineRepository.saveEntryIfAbsent(orderId, entry);
        }
    }

    private String readReason(EventEnvelope event) {
        return jsonMapper.treeToValue(event.data(), FailureData.class).reason();
    }
}
