package com.example.pizzadelivery.delivery.controller;

import com.example.pizzadelivery.delivery.dto.DeliveryResponse;
import com.example.pizzadelivery.delivery.service.DeliveryService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeliveryController {

    private final DeliveryService deliveryService;

    DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @GetMapping("/deliveries/{orderId}")
    DeliveryResponse getDelivery(@PathVariable UUID orderId) {
        return deliveryService.getDelivery(orderId);
    }
}
