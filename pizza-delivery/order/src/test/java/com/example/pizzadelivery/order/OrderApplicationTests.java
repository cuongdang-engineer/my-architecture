package com.example.pizzadelivery.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.events.test.EventTestConfiguration;
import com.example.pizzadelivery.events.test.TestEvents;
import com.example.pizzadelivery.order.dto.OrderResponse;
import com.example.pizzadelivery.order.dto.OrderStatus;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = {
    "pizza-delivery.events.relay-interval=20ms",
    "pizza-delivery.events.retry.initial-interval=10ms"
})
@AutoConfigureMockMvc
@Import(EventTestConfiguration.class)
class OrderApplicationTests {

    private static final Map<String, Object> NO_DATA = Map.of();
    private static final Map<String, Object> AMOUNT = Map.of("amountCents", 2700);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private TestEvents testEvents;

    @Test
    void placesAnOrderAndPublishesOrderReceived() throws Exception {
        var response = postOrder("""
                {
                  "requestId": "%s",
                  "items": [
                    {"productCode": "PEPPERONI", "quantity": 2},
                    {"productCode": "ICE_TEA", "quantity": 1}
                  ],
                  "deliveryAddress": "1 Main Street",
                  "simulateFailure": "KITCHEN"
                }
                """.formatted(UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.deliveryAddress").value("1 Main Street"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].productCode").value("PEPPERONI"))
                .andExpect(jsonPath("$.items[0].name").value("Pepperoni pizza"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].unitPriceCents").value(1200))
                .andExpect(jsonPath("$.items[1].productCode").value("ICE_TEA"))
                .andExpect(jsonPath("$.totalCents").value(2700))
                .andExpect(jsonPath("$.timeline.length()").value(1))
                .andExpect(jsonPath("$.timeline[0].type").value("OrderReceived"))
                .andExpect(jsonPath("$.timeline[0].reason").isEmpty());
        var order = readOrder(response);

        assertThat(order.orderNumber()).isGreaterThanOrEqualTo(1001);
        assertThat(getOrder(order.orderId())).isEqualTo(order);
        var event = testEvents.awaitEvent("OrderReceived", order.orderId());
        assertThat(event.occurredAt()).isEqualTo(order.timeline().getFirst().occurredAt());
        assertThat(event.data()).isEqualTo(jsonMapper.readTree("""
                {
                  "orderNumber": %d,
                  "items": [
                    {"productCode": "PEPPERONI", "name": "Pepperoni pizza", "quantity": 2},
                    {"productCode": "ICE_TEA", "name": "Ice tea", "quantity": 1}
                  ],
                  "totalCents": 2700,
                  "deliveryAddress": "1 Main Street",
                  "simulateFailure": "KITCHEN"
                }
                """.formatted(order.orderNumber())));
    }

    @Test
    void returnsTheSameOrderForConcurrentRetries() throws Exception {
        var requestId = UUID.randomUUID();

        var orders = runConcurrently(5, () -> placeOrder(requestId));

        assertThat(orders.stream().distinct()).hasSize(1);
        assertThat(placeOrder(requestId).orderId()).isEqualTo(orders.getFirst().orderId());
        var orderId = orders.getFirst().orderId();
        await().until(() -> countRows("SELECT count(*) FROM outbox WHERE order_id = ?", orderId) == 0);
        testEvents.send("PaymentAuthorized", orderId, AMOUNT);
        testEvents.awaitEvent("PaymentAuthorized", orderId);
        assertThat(testEvents.findEvents("OrderReceived", orderId)).hasSize(1);
        assertThat(countRows("SELECT count(*) FROM orders WHERE request_id = ?", requestId)).isEqualTo(1);
    }

    @Test
    void usesNoSimulatedFailureByDefault() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        var event = testEvents.awaitEvent("OrderReceived", orderId);

        assertThat(event.data().get("simulateFailure").asString()).isEqualTo("NONE");
    }

    @Test
    void rejectsAnUnknownProduct() throws Exception {
        var requestId = UUID.randomUUID();

        postOrder("""
                {"requestId": "%s", "items": [{"productCode": "SUSHI", "quantity": 1}], "deliveryAddress": "1 Main Street"}
                """.formatted(requestId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNKNOWN_PRODUCT"));

        assertThat(countRows("SELECT count(*) FROM orders WHERE request_id = ?", requestId)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        """
        {"items": [{"productCode": "ICE_TEA", "quantity": 1}], "deliveryAddress": "1 Main Street"}
        """,
        """
        {"requestId": "7f3f0c1e-54a5-4b3f-9a53-0a4c39f7a001", "items": [], "deliveryAddress": "1 Main Street"}
        """,
        """
        {"requestId": "7f3f0c1e-54a5-4b3f-9a53-0a4c39f7a001", "items": [null], "deliveryAddress": "1 Main Street"}
        """,
        """
        {"requestId": "7f3f0c1e-54a5-4b3f-9a53-0a4c39f7a001",
         "items": [{"productCode": "ICE_TEA", "quantity": 0}], "deliveryAddress": "1 Main Street"}
        """,
        """
        {"requestId": "7f3f0c1e-54a5-4b3f-9a53-0a4c39f7a001",
         "items": [{"productCode": "ICE_TEA", "quantity": 21}], "deliveryAddress": "1 Main Street"}
        """,
        """
        {"requestId": "7f3f0c1e-54a5-4b3f-9a53-0a4c39f7a001",
         "items": [{"productCode": "ICE_TEA", "quantity": 1}], "deliveryAddress": " "}
        """,
        """
        {"requestId": "7f3f0c1e-54a5-4b3f-9a53-0a4c39f7a001",
         "items": [{"productCode": "ICE_TEA", "quantity": 1}], "deliveryAddress": "1 Main Street",
         "simulateFailure": "WEATHER"}
        """
    })
    void rejectsAnInvalidBody(String body) throws Exception {
        postOrder(body).andExpect(status().isBadRequest());
    }

    @Test
    void returnsNotFoundForAnUnknownOrder() throws Exception {
        mockMvc.perform(get("/orders/{orderId}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void recordsEveryStepUntilTheOrderIsDelivered() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        testEvents.send("PaymentAuthorized", orderId, AMOUNT);
        testEvents.send("KitchenAccepted", orderId, NO_DATA);
        testEvents.send("PreparationStarted", orderId, NO_DATA);
        testEvents.send("PizzaPrepared", orderId, NO_DATA);
        testEvents.send("DeliveryStarted", orderId, NO_DATA);
        var order = awaitEntry(orderId, "DeliveryStarted");
        assertThat(order.status()).isEqualTo(OrderStatus.IN_PROGRESS);

        testEvents.send("OrderDelivered", orderId, NO_DATA);
        order = awaitStatus(orderId, OrderStatus.DELIVERED);
        assertThat(findEntryTypes(order)).containsExactly(
                "OrderReceived",
                "PaymentAuthorized",
                "KitchenAccepted",
                "PreparationStarted",
                "PizzaPrepared",
                "DeliveryStarted",
                "OrderDelivered");
        assertThat(order.timeline()).allMatch(entry -> entry.reason() == null);
    }

    @Test
    void cancelsTheOrderWhenThePaymentFails() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        testEvents.send("PaymentFailed", orderId, Map.of("reason", "The card was declined"));

        var order = awaitEntry(orderId, "PaymentFailed");
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(findEntryTypes(order)).containsExactly("OrderReceived", "PaymentFailed");
        assertThat(findReason(order, "PaymentFailed")).isEqualTo("The card was declined");
    }

    @Test
    void cancelsTheOrderAfterTheRefundWhenTheKitchenRejects() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        testEvents.send("PaymentAuthorized", orderId, AMOUNT);
        testEvents.send("KitchenRejected", orderId, Map.of("reason", "The kitchen ran out of dough"));
        var order = awaitEntry(orderId, "KitchenRejected");
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLING);
        assertThat(findReason(order, "KitchenRejected")).isEqualTo("The kitchen ran out of dough");

        testEvents.send("PaymentRefunded", orderId, AMOUNT);
        order = awaitStatus(orderId, OrderStatus.CANCELLED);
        assertThat(findEntryTypes(order))
                .containsExactly("OrderReceived", "PaymentAuthorized", "KitchenRejected", "PaymentRefunded");
    }

    @Test
    void cancelsTheOrderAfterBothCompensationsWhenTheDeliveryFails() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        testEvents.send("PaymentAuthorized", orderId, AMOUNT);
        testEvents.send("DeliveryFailed", orderId, Map.of("reason", "Nobody was at the address"));
        var order = awaitEntry(orderId, "DeliveryFailed");
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLING);
        assertThat(findReason(order, "DeliveryFailed")).isEqualTo("Nobody was at the address");

        testEvents.send("PizzaDiscarded", orderId, NO_DATA);
        assertThat(awaitEntry(orderId, "PizzaDiscarded").status()).isEqualTo(OrderStatus.CANCELLING);

        testEvents.send("PaymentRefunded", orderId, AMOUNT);
        order = awaitStatus(orderId, OrderStatus.CANCELLED);
        assertThat(findEntryTypes(order)).containsExactly(
                "OrderReceived", "PaymentAuthorized", "DeliveryFailed", "PizzaDiscarded", "PaymentRefunded");
    }

    @Test
    void recordsARepeatedEventOnce() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        var paymentAuthorized = testEvents.send("PaymentAuthorized", orderId, AMOUNT);
        testEvents.send(paymentAuthorized);
        testEvents.send("PaymentAuthorized", orderId, AMOUNT);
        testEvents.send("KitchenAccepted", orderId, NO_DATA);

        var order = awaitEntry(orderId, "KitchenAccepted");
        assertThat(findEntryTypes(order)).containsExactly("OrderReceived", "PaymentAuthorized", "KitchenAccepted");
        assertThat(order.timeline().get(1).occurredAt())
                .isCloseTo(paymentAuthorized.occurredAt(), within(1, ChronoUnit.MICROS));
    }

    @Test
    void ignoresALateStepWhileTheOrderIsCancelling() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        testEvents.send("KitchenRejected", orderId, Map.of("reason", "The kitchen ran out of dough"));
        testEvents.send("PreparationStarted", orderId, NO_DATA);
        testEvents.send("PizzaDiscarded", orderId, NO_DATA);
        testEvents.send("OrderDelivered", orderId, NO_DATA);
        testEvents.send("PaymentRefunded", orderId, AMOUNT);

        var order = awaitStatus(orderId, OrderStatus.CANCELLED);
        assertThat(findEntryTypes(order)).containsExactly("OrderReceived", "KitchenRejected", "PaymentRefunded");
    }

    @Test
    void ignoresALateFailureOfADeliveredOrder() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();
        testEvents.send("OrderDelivered", orderId, NO_DATA);
        var deliveredOrder = awaitStatus(orderId, OrderStatus.DELIVERED);

        var lateFailure = testEvents.send("DeliveryFailed", orderId, Map.of("reason", "Nobody was at the address"));

        awaitProcessed(lateFailure);
        assertThat(getOrder(orderId)).isEqualTo(deliveredOrder);
    }

    @Test
    void ignoresUnknownEventTypesAndOrders() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();

        var unknownType = testEvents.send("PizzaPhotographed", orderId, NO_DATA);
        var unknownOrder = testEvents.send("PaymentAuthorized", UUID.randomUUID(), AMOUNT);

        awaitProcessed(unknownType);
        awaitProcessed(unknownOrder);
        assertThat(findEntryTypes(getOrder(orderId))).containsExactly("OrderReceived");
    }

    @Test
    void movesAnUnreadableEventToTheDeadLetterTopic() throws Exception {
        var orderId = placeOrder(UUID.randomUUID()).orderId();
        var unreadableEvent = "unreadable event of " + orderId;

        testEvents.sendText(orderId, unreadableEvent);
        testEvents.send("PaymentAuthorized", orderId, AMOUNT);

        testEvents.awaitDeadLetter(unreadableEvent);
        assertThat(findEntryTypes(awaitEntry(orderId, "PaymentAuthorized")))
                .containsExactly("OrderReceived", "PaymentAuthorized");
    }

    private ResultActions postOrder(String body) throws Exception {
        return mockMvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private OrderResponse placeOrder(UUID requestId) throws Exception {
        return readOrder(postOrder("""
                {
                  "requestId": "%s",
                  "items": [{"productCode": "PEPPERONI", "quantity": 2}, {"productCode": "ICE_TEA", "quantity": 1}],
                  "deliveryAddress": "1 Main Street"
                }
                """.formatted(requestId))
                .andExpect(status().isCreated()));
    }

    private OrderResponse getOrder(UUID orderId) throws Exception {
        return readOrder(mockMvc.perform(get("/orders/{orderId}", orderId)).andExpect(status().isOk()));
    }

    private OrderResponse readOrder(ResultActions response) throws Exception {
        return jsonMapper.readValue(response.andReturn().getResponse().getContentAsString(), OrderResponse.class);
    }

    private OrderResponse awaitEntry(UUID orderId, String type) {
        return await().until(() -> getOrder(orderId), order -> findEntryTypes(order).contains(type));
    }

    private OrderResponse awaitStatus(UUID orderId, OrderStatus status) {
        return await().until(() -> getOrder(orderId), order -> order.status() == status);
    }

    private void awaitProcessed(EventEnvelope event) {
        await().until(() ->
                countRows("SELECT count(*) FROM processed_event WHERE event_id = ?", event.eventId()) == 1);
    }

    private List<String> findEntryTypes(OrderResponse order) {
        return order.timeline().stream().map(OrderResponse.TimelineEntry::type).toList();
    }

    private String findReason(OrderResponse order, String type) {
        return order.timeline().stream()
                .filter(entry -> entry.type().equals(type))
                .findFirst()
                .orElseThrow()
                .reason();
    }

    private int countRows(String sql, UUID id) {
        return jdbcClient.sql(sql).param(id).query(Integer.class).single();
    }

    private <T> List<T> runConcurrently(int times, Callable<T> task) throws Exception {
        var results = new ArrayList<T>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var tasks = new ArrayList<Callable<T>>();
            for (int index = 0; index < times; index++) {
                tasks.add(task);
            }
            for (var future : executor.invokeAll(tasks)) {
                results.add(future.get());
            }
        }
        return results;
    }
}
