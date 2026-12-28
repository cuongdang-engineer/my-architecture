package com.example.pizzadelivery.delivery.service;

import com.example.pizzadelivery.delivery.config.DeliveryProperties;
import com.example.pizzadelivery.delivery.dto.DeliveryResponse;
import com.example.pizzadelivery.delivery.dto.OrderReceivedData;
import com.example.pizzadelivery.delivery.dto.SimulatedFailure;
import com.example.pizzadelivery.delivery.repository.DeliveryRepository;
import com.example.pizzadelivery.delivery.repository.DeliveryStatus;
import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.events.repository.ProcessedEventRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final JsonMapper jsonMapper;
    private final DeliveryProperties deliveryProperties;

    DeliveryService(
            DeliveryRepository deliveryRepository,
            ProcessedEventRepository processedEventRepository,
            JsonMapper jsonMapper,
            DeliveryProperties deliveryProperties) {
        this.deliveryRepository = deliveryRepository;
        this.processedEventRepository = processedEventRepository;
        this.jsonMapper = jsonMapper;
        this.deliveryProperties = deliveryProperties;
    }

    public DeliveryResponse getDelivery(UUID orderId) {
        var delivery = deliveryRepository.findDelivery(orderId)
                .orElseThrow(() -> new DeliveryException(DeliveryErrorCode.DELIVERY_NOT_FOUND));
        return new DeliveryResponse(
                delivery.orderId(),
                delivery.orderNumber(),
                delivery.address(),
                delivery.status(),
                delivery.updatedAt());
    }

    @Transactional
    public void handleEvent(EventEnvelope event) {
        if (!processedEventRepository.saveIfAbsent(event.eventId())) {
            return;
        }
        var orderId = event.orderId();
        switch (event.type()) {
            case DeliveryEventTypes.ORDER_RECEIVED ->
                    openDelivery(orderId, jsonMapper.treeToValue(event.data(), OrderReceivedData.class));
            case DeliveryEventTypes.PIZZA_PREPARED -> startCollection(orderId);
            case DeliveryEventTypes.PAYMENT_FAILED, DeliveryEventTypes.KITCHEN_REJECTED -> cancelDelivery(orderId);
            default -> { }
        }
    }

    private void openDelivery(UUID orderId, OrderReceivedData order) {
        boolean simulateAbsence = order.simulateFailure() == SimulatedFailure.DELIVERY;
        deliveryRepository.saveDeliveryIfAbsent(
                orderId,
                order.orderNumber(),
                order.deliveryAddress(),
                simulateAbsence,
                DeliveryStatus.WAITING_FOR_PIZZA);
    }

    private void startCollection(UUID orderId) {
        deliveryRepository.startStep(
                orderId,
                DeliveryStatus.WAITING_FOR_PIZZA,
                DeliveryStatus.COLLECTING,
                deliveryProperties.collectionTime());
    }

    private void cancelDelivery(UUID orderId) {
        deliveryRepository.updateStatus(orderId, DeliveryStatus.WAITING_FOR_PIZZA, DeliveryStatus.CANCELLED);
    }
}
