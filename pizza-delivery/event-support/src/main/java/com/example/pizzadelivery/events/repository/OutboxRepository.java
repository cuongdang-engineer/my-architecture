package com.example.pizzadelivery.events.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OutboxRepository {

    private static final int RELAY_LOCK_ID = 2;

    private final JdbcClient jdbcClient;

    OutboxRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void saveEvent(UUID orderId, String payload) {
        jdbcClient.sql("INSERT INTO outbox (order_id, payload) VALUES (?, ?)")
                .params(orderId, payload)
                .update();
    }

    public boolean tryLockRelay() {
        return jdbcClient.sql("SELECT pg_try_advisory_xact_lock(?)")
                .param(RELAY_LOCK_ID)
                .query(Boolean.class)
                .single();
    }

    public List<OutboxEvent> findOldestEvents(int limit) {
        return jdbcClient.sql("SELECT id, order_id, payload FROM outbox ORDER BY id LIMIT ?")
                .param(limit)
                .query(OutboxEvent.class)
                .list();
    }

    public void deleteEvent(long id) {
        jdbcClient.sql("DELETE FROM outbox WHERE id = ?").param(id).update();
    }
}
