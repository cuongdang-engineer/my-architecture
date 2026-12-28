package com.example.pizzadelivery.kitchen;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
    "kitchen.accepted-time=0s",
    "kitchen.preparation-time=0s",
    "kitchen.step-poll-interval=20ms",
    "pizza-delivery.events.relay-interval=20ms",
    "pizza-delivery.events.retry.initial-interval=10ms"
})
@AutoConfigureMockMvc
@Import(EventTestConfiguration.class)
class KitchenApplicationTests {

    private static final long ORDER_NUMBER = 1001;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestEvents testEvents;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void preparesThePizzaAfterThePayment() throws Exception {
        var orderId = UUID.randomUUID();

        sendOrderReceived(orderId, "NONE");
        awaitStatus(orderId, "WAITING_FOR_PAYMENT");
        testEvents.send("PaymentAuthorized", orderId, Map.of("amountCents", 1200));

        testEvents.awaitEvent("KitchenAccepted", orderId);
        testEvents.awaitEvent("PreparationStarted", orderId);
        testEvents.awaitEvent("PizzaPrepared", orderId);
        mockMvc.perform(get("/tickets/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.orderNumber").value(ORDER_NUMBER))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].productCode").value("PEPPERONI"))
                .andExpect(jsonPath("$.items[0].name").value("Pepperoni pizza"))
                .andExpect(jsonPath("$.items[0].quantity").value(1))
                .andExpect(jsonPath("$.status").value("PREPARED"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void rejectsTheOrder() throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "KITCHEN");

        testEvents.send("PaymentAuthorized", orderId, Map.of("amountCents", 1200));

        var rejected = testEvents.awaitEvent("KitchenRejected", orderId);
        assertThat(rejected.data().get("reason").asString()).isEqualTo("The kitchen ran out of dough");
        assertStatus(orderId, "REJECTED");
        assertEventCount("KitchenAccepted", orderId, 0);
    }

    @Test
    void cancelsTheTicketWhenThePaymentFails() throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "PAYMENT");
        testEvents.send("PaymentFailed", orderId, Map.of("reason", "Any reason"));
        awaitStatus(orderId, "CANCELLED");

        testEvents.send("PaymentAuthorized", orderId, Map.of("amountCents", 1200));

        awaitAllEventsHandled(orderId);
        assertEventCount("KitchenAccepted", orderId, 0);
        assertStatus(orderId, "CANCELLED");
    }

    @Test
    void discardsThePizzaWhenTheDeliveryFails() throws Exception {
        var orderId = UUID.randomUUID();
        preparePizza(orderId);

        testEvents.send("DeliveryFailed", orderId, Map.of("reason", "Any reason"));

        testEvents.awaitEvent("PizzaDiscarded", orderId);
        assertStatus(orderId, "DISCARDED");
    }

    @Test
    void handlesARepeatedEventOnce() throws Exception {
        var orderId = UUID.randomUUID();

        var orderReceived = sendOrderReceived(orderId, "NONE");
        testEvents.send(orderReceived);
        var paymentAuthorized = testEvents.send("PaymentAuthorized", orderId, Map.of("amountCents", 1200));
        testEvents.send(paymentAuthorized);
        testEvents.awaitEvent("PizzaPrepared", orderId);
        var deliveryFailed = testEvents.send("DeliveryFailed", orderId, Map.of("reason", "Any reason"));
        testEvents.send(deliveryFailed);

        awaitAllEventsHandled(orderId);
        assertEventCount("KitchenAccepted", orderId, 1);
        assertEventCount("PreparationStarted", orderId, 1);
        assertEventCount("PizzaPrepared", orderId, 1);
        assertEventCount("PizzaDiscarded", orderId, 1);
        assertStatus(orderId, "DISCARDED");
    }

    @Test
    void ignoresLatePaymentEventsAfterThePreparation() throws Exception {
        var orderId = UUID.randomUUID();
        preparePizza(orderId);

        testEvents.send("PaymentFailed", orderId, Map.of("reason", "Any reason"));
        testEvents.send("PaymentAuthorized", orderId, Map.of("amountCents", 1200));
        sendOrderReceived(orderId, "NONE");

        awaitAllEventsHandled(orderId);
        assertEventCount("KitchenAccepted", orderId, 1);
        assertEventCount("PizzaPrepared", orderId, 1);
        assertStatus(orderId, "PREPARED");
    }

    @Test
    void doesNotDiscardAPizzaThatWasNeverPrepared() throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "KITCHEN");
        testEvents.send("PaymentAuthorized", orderId, Map.of("amountCents", 1200));

        testEvents.send("DeliveryFailed", orderId, Map.of("reason", "Any reason"));

        awaitAllEventsHandled(orderId);
        assertEventCount("KitchenRejected", orderId, 1);
        assertEventCount("PizzaDiscarded", orderId, 0);
        assertStatus(orderId, "REJECTED");
    }

    @Test
    void rejectsUnknownOrder() throws Exception {
        mockMvc.perform(get("/tickets/{orderId}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TICKET_NOT_FOUND"));
    }

    private void preparePizza(UUID orderId) {
        sendOrderReceived(orderId, "NONE");
        testEvents.send("PaymentAuthorized", orderId, Map.of("amountCents", 1200));
        testEvents.awaitEvent("PizzaPrepared", orderId);
    }

    private EventEnvelope sendOrderReceived(UUID orderId, String simulateFailure) {
        var items = List.of(Map.of("productCode", "PEPPERONI", "name", "Pepperoni pizza", "quantity", 1));
        return testEvents.send("OrderReceived", orderId, Map.of(
                "orderNumber", ORDER_NUMBER,
                "items", items,
                "totalCents", 1200,
                "deliveryAddress", "1 Main Street",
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
        mockMvc.perform(get("/tickets/{orderId}", orderId))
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
