package com.example.pizzadelivery.order.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OrderItemRepository {

    private final JdbcClient jdbcClient;

    OrderItemRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void saveItem(UUID orderId, int lineNumber, OrderItem item) {
        jdbcClient.sql("""
                        INSERT INTO order_item (order_id, line_number, product_code, name, quantity, unit_price_cents)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """)
                .params(orderId, lineNumber, item.productCode(), item.name(), item.quantity(), item.unitPriceCents())
                .update();
    }

    public List<OrderItem> findItems(UUID orderId) {
        return jdbcClient.sql("""
                        SELECT product_code, name, quantity, unit_price_cents
                        FROM order_item
                        WHERE order_id = ?
                        ORDER BY line_number
                        """)
                .param(orderId)
                .query(OrderItem.class)
                .list();
    }
}
