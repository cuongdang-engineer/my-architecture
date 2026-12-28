package com.example.pizzadelivery.delivery.service;

import com.example.pizzadelivery.delivery.config.DeliveryProperties;
import com.example.pizzadelivery.delivery.dto.DeliveryFailedData;
import com.example.pizzadelivery.delivery.repository.DeliveryRepository;
import com.example.pizzadelivery.delivery.repository.DeliveryStatus;
import com.example.pizzadelivery.events.service.OutboxService;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryStepService {

    private static final String NOBODY_HOME_REASON = "Nobody was at the address";

    private final DeliveryRepository deliveryRepository;
    private final OutboxService outboxService;
    private final DeliveryProperties deliveryProperties;

    DeliveryStepService(
            DeliveryRepository deliveryRepository, OutboxService outboxService, DeliveryProperties deliveryProperties) {
        this.deliveryRepository = deliveryRepository;
        this.outboxService = outboxService;
        this.deliveryProperties = deliveryProperties;
    }

    @Transactional
    public void completeDueSteps() {
        for (var delivery : deliveryRepository.lockDueDeliveries(deliveryProperties.stepBatchSize())) {
            if (delivery.status() == DeliveryStatus.COLLECTING) {
                startDelivery(delivery.orderId());
            } else if (delivery.simulateAbsence()) {
                failDelivery(delivery.orderId());
            } else {
                finishDelivery(delivery.orderId());
            }
        }
    }

    private void startDelivery(UUID orderId) {
        if (deliveryRepository.startStep(
                orderId, DeliveryStatus.COLLECTING, DeliveryStatus.DELIVERING, deliveryProperties.travelTime())) {
            outboxService.saveEvent(DeliveryEventTypes.DELIVERY_STARTED, orderId, Map.of());
        }
    }

    private void finishDelivery(UUID orderId) {
        if (deliveryRepository.updateStatus(orderId, DeliveryStatus.DELIVERING, DeliveryStatus.DELIVERED)) {
            outboxService.saveEvent(DeliveryEventTypes.ORDER_DELIVERED, orderId, Map.of());
        }
    }

    private void failDelivery(UUID orderId) {
        if (deliveryRepository.updateStatus(orderId, DeliveryStatus.DELIVERING, DeliveryStatus.FAILED)) {
            outboxService.saveEvent(
                    DeliveryEventTypes.DELIVERY_FAILED, orderId, new DeliveryFailedData(NOBODY_HOME_REASON));
        }
    }
}
