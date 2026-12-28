package com.example.pizzadelivery.order.repository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OrderTimelineRepository {

    private final JdbcClient jdbcClient;

    OrderTimelineRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void saveEntryIfAbsent(UUID orderId, TimelineEntry entry) {
        jdbcClient.sql("""
                        INSERT INTO order_timeline (order_id, event_type, occurred_at, reason)
                        VALUES (?, ?, ?, ?)
                        ON CONFLICT (order_id, event_type) DO NOTHING
                        """)
                .params(orderId, entry.eventType(),
                        OffsetDateTime.ofInstant(entry.occurredAt(), ZoneOffset.UTC), entry.reason())
                .update();
    }

    public List<TimelineEntry> findEntries(UUID orderId) {
        return jdbcClient.sql("""
                        SELECT event_type, occurred_at, reason
                        FROM order_timeline
                        WHERE order_id = ?
                        ORDER BY id
                        """)
                .param(orderId)
                .query((resultSet, rowNumber) -> new TimelineEntry(
                        resultSet.getString("event_type"),
                        resultSet.getObject("occurred_at", OffsetDateTime.class).toInstant(),
                        resultSet.getString("reason")))
                .list();
    }
}
