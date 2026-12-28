package com.example.pizzadelivery.events.repository;

import com.example.pizzadelivery.events.config.EventSupportProperties;
import java.util.UUID;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OrderEventRepository {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    OrderEventRepository(KafkaTemplate<String, String> kafkaTemplate, EventSupportProperties eventSupportProperties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = eventSupportProperties.topic();
    }

    public void publishEvent(UUID orderId, String payload) {
        kafkaTemplate.send(topic, orderId.toString(), payload).join();
    }
}
