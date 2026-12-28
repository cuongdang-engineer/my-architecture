package com.example.pizzadelivery.events.test;

import static org.awaitility.Awaitility.await;

import com.example.pizzadelivery.events.config.EventSupportProperties;
import com.example.pizzadelivery.events.dto.EventEnvelope;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

public class TestEvents {

    private final List<EventEnvelope> publishedEvents = new CopyOnWriteArrayList<>();
    private final List<String> deadLetters = new CopyOnWriteArrayList<>();
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;

    TestEvents(
            KafkaTemplate<String, String> kafkaTemplate,
            JsonMapper jsonMapper,
            EventSupportProperties eventSupportProperties) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = eventSupportProperties.topic();
    }

    @KafkaListener(topics = "${pizza-delivery.events.topic}", groupId = "test-events")
    void recordEvent(ConsumerRecord<String, String> record) {
        var payload = record.value();
        if (payload.startsWith("{")) {
            publishedEvents.add(jsonMapper.readValue(payload, EventEnvelope.class));
        }
    }

    @KafkaListener(topics = "${pizza-delivery.events.dead-letter-topic}", groupId = "test-dead-letters")
    void recordDeadLetter(ConsumerRecord<String, String> record) {
        deadLetters.add(record.value());
    }

    public EventEnvelope send(String type, UUID orderId, Object data) {
        var event = new EventEnvelope(UUID.randomUUID(), type, orderId, Instant.now(), jsonMapper.valueToTree(data));
        send(event);
        return event;
    }

    public void send(EventEnvelope event) {
        sendText(event.orderId(), jsonMapper.writeValueAsString(event));
    }

    public void sendText(UUID orderId, String payload) {
        kafkaTemplate.send(topic, orderId.toString(), payload).join();
    }

    public EventEnvelope awaitEvent(String type, UUID orderId) {
        return await().until(() -> findEvents(type, orderId).stream().findFirst().orElse(null), Objects::nonNull);
    }

    public List<EventEnvelope> findEvents(String type, UUID orderId) {
        return publishedEvents.stream()
                .filter(event -> event.type().equals(type) && event.orderId().equals(orderId))
                .toList();
    }

    public void awaitDeadLetter(String payload) {
        await().until(() -> deadLetters.contains(payload));
    }
}
