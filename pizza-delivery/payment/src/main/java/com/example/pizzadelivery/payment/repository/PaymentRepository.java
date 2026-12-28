package com.example.pizzadelivery.payment.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository {

    private final JdbcClient jdbcClient;

    PaymentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public boolean savePaymentIfAbsent(UUID orderId, PaymentStatus status, int amountCents) {
        int inserted = jdbcClient.sql("""
                        INSERT INTO payment (order_id, status, amount_cents, updated_at)
                        VALUES (?, ?, ?, now())
                        ON CONFLICT DO NOTHING
                        """)
                .params(orderId, status.name(), amountCents)
                .update();
        return inserted == 1;
    }

    public Optional<Payment> updateStatus(UUID orderId, PaymentStatus currentStatus, PaymentStatus newStatus) {
        return jdbcClient.sql("""
                        UPDATE payment SET status = ?, updated_at = now()
                        WHERE order_id = ? AND status = ?
                        RETURNING order_id, status, amount_cents, updated_at
                        """)
                .params(newStatus.name(), orderId, currentStatus.name())
                .query(Payment.class)
                .optional();
    }

    public Optional<Payment> findPayment(UUID orderId) {
        return jdbcClient.sql("SELECT order_id, status, amount_cents, updated_at FROM payment WHERE order_id = ?")
                .param(orderId)
                .query(Payment.class)
                .optional();
    }
}
