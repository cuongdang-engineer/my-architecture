package com.example.pizzadelivery.payment;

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
    "pizza-delivery.events.relay-interval=20ms",
    "pizza-delivery.events.retry.initial-interval=10ms"
})
@AutoConfigureMockMvc
@Import(EventTestConfiguration.class)
class PaymentApplicationTests {

    private static final int TOTAL_CENTS = 1500;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestEvents testEvents;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void authorizesThePayment() throws Exception {
        var orderId = UUID.randomUUID();

        sendOrderReceived(orderId, "NONE");

        var authorized = testEvents.awaitEvent("PaymentAuthorized", orderId);
        assertThat(authorized.data().get("amountCents").asInt()).isEqualTo(TOTAL_CENTS);
        mockMvc.perform(get("/payments/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.status").value("AUTHORIZED"))
                .andExpect(jsonPath("$.amountCents").value(TOTAL_CENTS))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void declinesThePayment() throws Exception {
        var orderId = UUID.randomUUID();

        sendOrderReceived(orderId, "PAYMENT");

        var failed = testEvents.awaitEvent("PaymentFailed", orderId);
        assertThat(failed.data().get("reason").asString()).isEqualTo("The card was declined");
        assertStatus(orderId, "FAILED");
        assertEventCount("PaymentAuthorized", orderId, 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"KitchenRejected", "DeliveryFailed"})
    void refundsThePayment(String failureType) throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "NONE");

        testEvents.send(failureType, orderId, Map.of("reason", "Any reason"));

        var refunded = testEvents.awaitEvent("PaymentRefunded", orderId);
        assertThat(refunded.data().get("amountCents").asInt()).isEqualTo(TOTAL_CENTS);
        assertStatus(orderId, "REFUNDED");
    }

    @Test
    void handlesARepeatedEventOnce() throws Exception {
        var orderId = UUID.randomUUID();

        var orderReceived = sendOrderReceived(orderId, "NONE");
        testEvents.send(orderReceived);
        var kitchenRejected = testEvents.send("KitchenRejected", orderId, Map.of("reason", "Any reason"));
        testEvents.send(kitchenRejected);

        awaitAllEventsHandled(orderId);
        assertEventCount("PaymentAuthorized", orderId, 1);
        assertEventCount("PaymentRefunded", orderId, 1);
        assertStatus(orderId, "REFUNDED");
    }

    @Test
    void ignoresLateEventsAfterTheRefund() throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "NONE");
        testEvents.send("KitchenRejected", orderId, Map.of("reason", "Any reason"));

        testEvents.send("DeliveryFailed", orderId, Map.of("reason", "Any reason"));
        sendOrderReceived(orderId, "NONE");

        awaitAllEventsHandled(orderId);
        assertEventCount("PaymentAuthorized", orderId, 1);
        assertEventCount("PaymentRefunded", orderId, 1);
        assertStatus(orderId, "REFUNDED");
    }

    @Test
    void doesNotRefundADeclinedPayment() throws Exception {
        var orderId = UUID.randomUUID();
        sendOrderReceived(orderId, "PAYMENT");

        testEvents.send("DeliveryFailed", orderId, Map.of("reason", "Any reason"));

        awaitAllEventsHandled(orderId);
        assertEventCount("PaymentFailed", orderId, 1);
        assertEventCount("PaymentRefunded", orderId, 0);
        assertStatus(orderId, "FAILED");
    }

    @Test
    void movesInvalidJsonToTheDeadLetterTopicAndContinues() throws Exception {
        var orderId = UUID.randomUUID();
        var invalidJson = "not json " + orderId;

        testEvents.sendText(orderId, invalidJson);
        sendOrderReceived(orderId, "NONE");

        testEvents.awaitDeadLetter(invalidJson);
        testEvents.awaitEvent("PaymentAuthorized", orderId);
        assertStatus(orderId, "AUTHORIZED");
    }

    @Test
    void rejectsUnknownOrder() throws Exception {
        mockMvc.perform(get("/payments/{orderId}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_FOUND"));
    }

    private EventEnvelope sendOrderReceived(UUID orderId, String simulateFailure) {
        var items = List.of(Map.of("productCode", "PEPPERONI", "name", "Pepperoni pizza", "quantity", 1));
        return testEvents.send("OrderReceived", orderId, Map.of(
                "orderNumber", 1001,
                "items", items,
                "totalCents", TOTAL_CENTS,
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
        mockMvc.perform(get("/payments/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(expectedStatus));
    }

    private int count(String sql) {
        return jdbcClient.sql(sql).query(Integer.class).single();
    }
}
