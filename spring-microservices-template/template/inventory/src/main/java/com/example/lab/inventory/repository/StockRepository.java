package com.example.lab.inventory.repository;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class StockRepository {

    private final JdbcClient jdbcClient;

    StockRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<Integer> findAvailable(String productId) {
        return jdbcClient.sql("SELECT available FROM stock WHERE product_id = ?")
                .param(productId)
                .query(Integer.class)
                .optional();
    }

    public void decreaseAvailable(String productId, int quantity, int initialStock) {
        jdbcClient.sql("""
                        INSERT INTO stock (product_id, available) VALUES (?, ?)
                        ON CONFLICT (product_id) DO UPDATE SET available = stock.available - ?
                        """)
                .params(productId, initialStock - quantity, quantity)
                .update();
    }
}
