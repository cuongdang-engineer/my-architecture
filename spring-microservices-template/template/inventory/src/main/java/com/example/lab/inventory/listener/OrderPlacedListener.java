package com.example.lab.inventory.listener;

import com.example.lab.inventory.dto.OrderPlacedEvent;
import com.example.lab.inventory.service.InventoryService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderPlacedListener {

    public static final String ORDER_PLACED_TOPIC = "order.placed";

    private final InventoryService inventoryService;

    OrderPlacedListener(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @KafkaListener(topics = ORDER_PLACED_TOPIC)
    void reserveStock(OrderPlacedEvent event) {
        inventoryService.reserveStock(event);
    }
}
