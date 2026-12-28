package com.example.pizzadelivery.delivery.scheduler;

import com.example.pizzadelivery.delivery.service.DeliveryStepService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DeliveryStepScheduler {

    private final DeliveryStepService deliveryStepService;

    DeliveryStepScheduler(DeliveryStepService deliveryStepService) {
        this.deliveryStepService = deliveryStepService;
    }

    @Scheduled(fixedDelayString = "${delivery.step-poll-interval}")
    void completeDueSteps() {
        deliveryStepService.completeDueSteps();
    }
}
