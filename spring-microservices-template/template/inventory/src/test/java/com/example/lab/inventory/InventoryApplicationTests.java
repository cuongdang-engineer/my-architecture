package com.example.lab.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.example.lab.inventory.dto.OrderPlacedEvent;
import com.example.lab.inventory.listener.OrderPlacedListener;
import com.example.lab.inventory.service.InventoryService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;

@SpringBootTest(properties =
        "spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JacksonJsonSerializer")
@Import(TestcontainersConfiguration.class)
class InventoryApplicationTests {

    @Autowired
    private KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate;

    @Autowired
    private InventoryService inventoryService;

    @Test
    void reservesStockOncePerOrder() {
        var orderPlaced = new OrderPlacedEvent(UUID.randomUUID(), "book", 2);
        var nextOrderPlaced = new OrderPlacedEvent(UUID.randomUUID(), "book", 1);

        send(orderPlaced);
        send(orderPlaced);
        send(nextOrderPlaced);

        await().untilAsserted(() -> assertThat(inventoryService.findStock("book").available()).isEqualTo(97));
    }

    private void send(OrderPlacedEvent orderPlaced) {
        kafkaTemplate.send(OrderPlacedListener.ORDER_PLACED_TOPIC, "book", orderPlaced).join();
    }
}
