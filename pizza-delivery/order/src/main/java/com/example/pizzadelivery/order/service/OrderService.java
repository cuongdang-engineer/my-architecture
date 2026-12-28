package com.example.pizzadelivery.order.service;

import com.example.pizzadelivery.events.service.OutboxService;
import com.example.pizzadelivery.order.dto.OrderReceivedData;
import com.example.pizzadelivery.order.dto.OrderResponse;
import com.example.pizzadelivery.order.dto.PlaceOrderRequest;
import com.example.pizzadelivery.order.repository.OrderItem;
import com.example.pizzadelivery.order.repository.OrderItemRepository;
import com.example.pizzadelivery.order.repository.OrderRepository;
import com.example.pizzadelivery.order.repository.OrderTimelineRepository;
import com.example.pizzadelivery.order.repository.TimelineEntry;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final MenuService menuService;
    private final OutboxService outboxService;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderTimelineRepository orderTimelineRepository;

    OrderService(
            MenuService menuService,
            OutboxService outboxService,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderTimelineRepository orderTimelineRepository) {
        this.menuService = menuService;
        this.outboxService = outboxService;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderTimelineRepository = orderTimelineRepository;
    }

    @Transactional
    public OrderResponse placeOrder(PlaceOrderRequest request) {
        var requestId = request.requestId();
        var deliveryAddress = request.deliveryAddress();
        var items = menuService.priceItems(request.items());
        int totalCents = calculateTotalCents(items);
        var orderId = UUID.randomUUID();
        var orderNumber = orderRepository.saveOrderIfAbsent(orderId, requestId, deliveryAddress, totalCents);
        if (orderNumber.isEmpty()) {
            return loadOrder(orderRepository.findOrderIdByRequestId(requestId));
        }
        saveItems(orderId, items);
        publishOrderReceived(orderId, new OrderReceivedData(
                orderNumber.get(), toEventItems(items), totalCents, deliveryAddress, request.simulateFailure()));
        return loadOrder(orderId);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId) {
        return loadOrder(orderId);
    }

    private int calculateTotalCents(List<OrderItem> items) {
        return items.stream().mapToInt(item -> item.quantity() * item.unitPriceCents()).sum();
    }

    private void saveItems(UUID orderId, List<OrderItem> items) {
        for (int index = 0; index < items.size(); index++) {
            orderItemRepository.saveItem(orderId, index + 1, items.get(index));
        }
    }

    private void publishOrderReceived(UUID orderId, OrderReceivedData data) {
        var event = outboxService.saveEvent(OrderEventTypes.ORDER_RECEIVED, orderId, data);
        var entry = new TimelineEntry(event.type(), event.occurredAt(), null);
        orderTimelineRepository.saveEntryIfAbsent(orderId, entry);
    }

    private OrderResponse loadOrder(UUID orderId) {
        var order = orderRepository.findOrder(orderId)
                .orElseThrow(() -> new OrderException(OrderErrorCode.ORDER_NOT_FOUND));
        var items = orderItemRepository.findItems(orderId);
        var timeline = orderTimelineRepository.findEntries(orderId);
        return new OrderResponse(
                order.orderId(),
                order.orderNumber(),
                OrderProgress.fromTimeline(timeline).calculateStatus(),
                order.deliveryAddress(),
                toResponseItems(items),
                order.totalCents(),
                toResponseTimeline(timeline));
    }

    private List<OrderReceivedData.Item> toEventItems(List<OrderItem> items) {
        return items.stream()
                .map(item -> new OrderReceivedData.Item(item.productCode(), item.name(), item.quantity()))
                .toList();
    }

    private List<OrderResponse.Item> toResponseItems(List<OrderItem> items) {
        return items.stream()
                .map(item -> new OrderResponse.Item(
                        item.productCode(), item.name(), item.quantity(), item.unitPriceCents()))
                .toList();
    }

    private List<OrderResponse.TimelineEntry> toResponseTimeline(List<TimelineEntry> timeline) {
        return timeline.stream()
                .map(entry -> new OrderResponse.TimelineEntry(entry.eventType(), entry.occurredAt(), entry.reason()))
                .toList();
    }
}
