package com.example.pizzadelivery.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.events.test.EventTestConfiguration;
import com.example.pizzadelivery.events.test.TestEvents;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "delivery.collection-time=0s",
    "delivery.travel-time=0s",
    "delivery.step-poll-interval=20ms",
    "pizza-delivery.events.relay-interval=20ms",
    "pizza-delivery.events.retry.initial-interval=10ms"
})
@AutoConfigureMockMvc
@Import(EventTestConfiguration.class)
class DeliveryApplicationTests {

    private static final long ORDER_NUMBER = 1001;
    private static final String ADDRESS = "1 Main Street";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestEvents testEvents;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void deliversThePreparedPizza() throws Exception {
        var orderId = UUID.randomUUID();

        sendOrderReceived(orderId, "NONE");
        awaitStatus(orderId, "WAITING_FOR_PIZZA");
        testEvents.send("PizzaPrepared", orderId, Map.of());

        testEvents.awaitEvent("DeliveryStarted", orderId);
        testEvents.awaitEvent("OrderDelivered", orderId);
        mockMvc.perform(get("/deliveries/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.orderNumber").value(ORDER_NUMBER))
                .andExpect(jsonPath("$.address").value(ADDRESS))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void failsTheDeliveryWhenNobodyIsHome() throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "DELIVERY");

        testEvents.send("PizzaPrepared", orderId, Map.of());

        var failed = testEvents.awaitEvent("DeliveryFailed", orderId);
        assertThat(failed.data().get("reason").asString()).isEqualTo("Nobody was at the address");
        assertEventCount("DeliveryStarted", orderId, 1);
        assertEventCount("OrderDelivered", orderId, 0);
        assertStatus(orderId, "FAILED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PaymentFailed", "KitchenRejected"})
    void cancelsTheDelivery(String failureType) throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "NONE");
        testEvents.send(failureType, orderId, Map.of("reason", "Any reason"));
        awaitStatus(orderId, "CANCELLED");

        testEvents.send("PizzaPrepared", orderId, Map.of());

        awaitAllEventsHandled(orderId);
        assertEventCount("DeliveryStarted", orderId, 0);
        assertStatus(orderId, "CANCELLED");
    }

    @Test
    void handlesARepeatedEventOnce() throws Exception {
        var orderId = UUID.randomUUID();

        var orderReceived = sendOrderReceived(orderId, "NONE");
        testEvents.send(orderReceived);
        var pizzaPrepared = testEvents.send("PizzaPrepared", orderId, Map.of());
        testEvents.send(pizzaPrepared);
        testEvents.awaitEvent("OrderDelivered", orderId);
        testEvents.send(pizzaPrepared);

        awaitAllEventsHandled(orderId);
        assertEventCount("DeliveryStarted", orderId, 1);
        assertEventCount("OrderDelivered", orderId, 1);
        assertStatus(orderId, "DELIVERED");
    }

    @Test
    void ignoresLateEventsAfterTheDelivery() throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "NONE");
        testEvents.send("PizzaPrepared", orderId, Map.of());
        testEvents.awaitEvent("OrderDelivered", orderId);

        testEvents.send("KitchenRejected", orderId, Map.of("reason", "Any reason"));
        testEvents.send("PizzaPrepared", orderId, Map.of());
        sendOrderReceived(orderId, "NONE");

        awaitAllEventsHandled(orderId);
        assertEventCount("DeliveryStarted", orderId, 1);
        assertEventCount("OrderDelivered", orderId, 1);
        assertStatus(orderId, "DELIVERED");
    }

    @Test
    void rejectsUnknownOrder() throws Exception {
        mockMvc.perform(get("/deliveries/{orderId}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DELIVERY_NOT_FOUND"));
    }

    private EventEnvelope sendOrderReceived(UUID orderId, String simulateFailure) {
        var items = List.of(Map.of("productCode", "PEPPERONI", "name", "Pepperoni pizza", "quantity", 1));
        return testEvents.send("OrderReceived", orderId, Map.of(
                "orderNumber", ORDER_NUMBER,
                "items", items,
                "totalCents", 1200,
                "deliveryAddress", ADDRESS,
                "simulateFailure", simulateFailure));
    }

    private void awaitAllEventsHandled(UUID orderId) {
        var lastHandledEvent = testEvents.send("LastHandledEvent", orderId, Map.of());
        await().until(() -> count("SELECT count(*) FROM processed_event WHERE event_id = '%s'"
                .formatted(lastHandledEvent.eventId())) == 1);
        await().until(() -> count("SELECT count(*) FROM outbox") == 0);
        testEvents.send("LastPublishedEvent", orderId, Map.of());
        testEvents.awaitEvent("LastPublishedEvent", orderId);
    }

    private void assertEventCount(String type, UUID orderId, int expectedCount) {
        assertThat(testEvents.findEvents(type, orderId)).hasSize(expectedCount);
    }

    private void assertStatus(UUID orderId, String expectedStatus) throws Exception {
        mockMvc.perform(get("/deliveries/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expectedStatus));
    }

    private void awaitStatus(UUID orderId, String expectedStatus) {
        await().untilAsserted(() -> assertStatus(orderId, expectedStatus));
    }

    private int count(String sql) {
        return jdbcClient.sql(sql).query(Integer.class).single();
    }
}
