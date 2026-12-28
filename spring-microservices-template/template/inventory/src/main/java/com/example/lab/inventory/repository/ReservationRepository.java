package com.example.lab.inventory.repository;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ReservationRepository {

    private final JdbcClient jdbcClient;

    ReservationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public boolean saveIfAbsent(UUID orderId) {
        int inserted = jdbcClient.sql("INSERT INTO reservation (order_id) VALUES (?) ON CONFLICT DO NOTHING")
                .param(orderId)
                .update();
        return inserted == 1;
    }
}
