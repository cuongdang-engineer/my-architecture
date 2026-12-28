package com.example.pizzadelivery.order.service;

import com.example.pizzadelivery.order.dto.OrderStatus;
import com.example.pizzadelivery.order.repository.TimelineEntry;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

record OrderProgress(Set<String> eventTypes) {

    private static final Map<String, Set<String>> COMPENSATIONS_BY_FAILURE = Map.of(
            OrderEventTypes.PAYMENT_FAILED, Set.of(),
            OrderEventTypes.KITCHEN_REJECTED, Set.of(OrderEventTypes.PAYMENT_REFUNDED),
            OrderEventTypes.DELIVERY_FAILED,
            Set.of(OrderEventTypes.PAYMENT_REFUNDED, OrderEventTypes.PIZZA_DISCARDED));

    private static final Set<String> COMPENSATIONS =
            Set.of(OrderEventTypes.PAYMENT_REFUNDED, OrderEventTypes.PIZZA_DISCARDED);

    static OrderProgress fromTimeline(List<TimelineEntry> timeline) {
        return new OrderProgress(timeline.stream().map(TimelineEntry::eventType).collect(Collectors.toSet()));
    }

    OrderStatus calculateStatus() {
        if (eventTypes.contains(OrderEventTypes.ORDER_DELIVERED)) {
            return OrderStatus.DELIVERED;
        }
        return findRequiredCompensations()
                .map(compensations -> eventTypes.containsAll(compensations)
                        ? OrderStatus.CANCELLED
                        : OrderStatus.CANCELLING)
                .orElse(OrderStatus.IN_PROGRESS);
    }

    boolean acceptsEvent(String eventType) {
        return switch (calculateStatus()) {
            case IN_PROGRESS -> !COMPENSATIONS.contains(eventType);
            case CANCELLING -> findRequiredCompensations().orElseThrow().contains(eventType);
            case DELIVERED, CANCELLED -> false;
        };
    }

    private Optional<Set<String>> findRequiredCompensations() {
        return eventTypes.stream()
                .filter(COMPENSATIONS_BY_FAILURE::containsKey)
                .map(COMPENSATIONS_BY_FAILURE::get)
                .findFirst();
    }
}
