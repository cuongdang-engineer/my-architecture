package com.example.lab.order.repository;

import com.example.lab.order.dto.OrderPlacedEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OrderEventRepository {

    public static final String ORDER_PLACED_TOPIC = "order.placed";

    private final KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate;

    OrderEventRepository(KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishOrderPlaced(OrderPlacedEvent event) {
        kafkaTemplate.send(ORDER_PLACED_TOPIC, event.orderId().toString(), event).join();
    }
}
