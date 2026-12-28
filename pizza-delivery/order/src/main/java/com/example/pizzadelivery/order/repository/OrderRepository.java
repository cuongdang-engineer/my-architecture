package com.example.pizzadelivery.order.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OrderRepository {

    private final JdbcClient jdbcClient;

    OrderRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<Long> saveOrderIfAbsent(UUID orderId, UUID requestId, String deliveryAddress, int totalCents) {
        return jdbcClient.sql("""
                        INSERT INTO orders (order_id, request_id, delivery_address, total_cents)
                        VALUES (?, ?, ?, ?)
                        ON CONFLICT (request_id) DO NOTHING
                        RETURNING order_number
                        """)
                .params(orderId, requestId, deliveryAddress, totalCents)
                .query(Long.class)
                .optional();
    }

    public Optional<Order> findOrder(UUID orderId) {
        return jdbcClient.sql("""
                        SELECT order_id, order_number, delivery_address, total_cents
                        FROM orders
                        WHERE order_id = ?
                        """)
                .param(orderId)
                .query(Order.class)
                .optional();
    }

    public UUID findOrderIdByRequestId(UUID requestId) {
        return jdbcClient.sql("SELECT order_id FROM orders WHERE request_id = ?")
                .param(requestId)
                .query(UUID.class)
                .single();
    }

    public boolean lockOrder(UUID orderId) {
        return jdbcClient.sql("SELECT order_id FROM orders WHERE order_id = ? FOR UPDATE")
                .param(orderId)
                .query(UUID.class)
                .optional()
                .isPresent();
    }
}
