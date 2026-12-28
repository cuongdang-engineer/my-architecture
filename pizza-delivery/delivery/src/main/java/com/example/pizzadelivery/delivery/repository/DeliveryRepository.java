package com.example.pizzadelivery.delivery.repository;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DeliveryRepository {

    private static final String SELECT_DELIVERY = """
            SELECT order_id, order_number, address, simulate_absence, status, updated_at
            FROM delivery
            """;

    private final JdbcClient jdbcClient;

    DeliveryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void saveDeliveryIfAbsent(
            UUID orderId, long orderNumber, String address, boolean simulateAbsence, DeliveryStatus status) {
        jdbcClient.sql("""
                        INSERT INTO delivery (order_id, order_number, address, simulate_absence, status, updated_at)
                        VALUES (?, ?, ?, ?, ?, now())
                        ON CONFLICT DO NOTHING
                        """)
                .params(orderId, orderNumber, address, simulateAbsence, status.name())
                .update();
    }

    public boolean updateStatus(UUID orderId, DeliveryStatus currentStatus, DeliveryStatus newStatus) {
        int updated = jdbcClient.sql("""
                        UPDATE delivery SET status = ?, next_step_at = NULL, updated_at = now()
                        WHERE order_id = ? AND status = ?
                        """)
                .params(newStatus.name(), orderId, currentStatus.name())
                .update();
        return updated == 1;
    }

    public boolean startStep(
            UUID orderId, DeliveryStatus currentStatus, DeliveryStatus newStatus, Duration stepTime) {
        int updated = jdbcClient.sql("""
                        UPDATE delivery
                        SET status = ?, next_step_at = now() + ? * interval '1 millisecond', updated_at = now()
                        WHERE order_id = ? AND status = ?
                        """)
                .params(newStatus.name(), stepTime.toMillis(), orderId, currentStatus.name())
                .update();
        return updated == 1;
    }

    public Optional<Delivery> findDelivery(UUID orderId) {
        return jdbcClient.sql(SELECT_DELIVERY + "WHERE order_id = ?")
                .param(orderId)
                .query(Delivery.class)
                .optional();
    }

    public List<Delivery> lockDueDeliveries(int limit) {
        return jdbcClient.sql(SELECT_DELIVERY + """
                        WHERE next_step_at <= now()
                        ORDER BY next_step_at
                        LIMIT ?
                        FOR UPDATE SKIP LOCKED
                        """)
                .param(limit)
                .query(Delivery.class)
                .list();
    }
}
