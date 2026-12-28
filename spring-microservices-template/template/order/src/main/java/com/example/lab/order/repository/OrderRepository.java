package com.example.lab.order.repository;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OrderRepository {

    private final JdbcClient jdbcClient;

    OrderRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void saveOrder(UUID orderId, String productId, int quantity) {
        jdbcClient.sql("INSERT INTO orders (id, product_id, quantity) VALUES (?, ?, ?)")
                .params(orderId, productId, quantity)
                .update();
    }
}
