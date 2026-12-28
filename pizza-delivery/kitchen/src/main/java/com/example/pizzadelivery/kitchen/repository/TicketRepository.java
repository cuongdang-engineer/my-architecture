package com.example.pizzadelivery.kitchen.repository;

import com.example.pizzadelivery.kitchen.dto.TicketItem;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class TicketRepository {

    private static final TypeReference<List<TicketItem>> ITEMS_TYPE = new TypeReference<>() {
    };

    private static final String SELECT_TICKET = """
            SELECT order_id, order_number, items, simulate_rejection, status, updated_at
            FROM ticket
            """;

    private final JdbcClient jdbcClient;
    private final JsonMapper jsonMapper;

    TicketRepository(JdbcClient jdbcClient, JsonMapper jsonMapper) {
        this.jdbcClient = jdbcClient;
        this.jsonMapper = jsonMapper;
    }

    public void saveTicketIfAbsent(
            UUID orderId, long orderNumber, List<TicketItem> items, boolean simulateRejection, TicketStatus status) {
        jdbcClient.sql("""
                        INSERT INTO ticket (order_id, order_number, items, simulate_rejection, status, updated_at)
                        VALUES (?, ?, ?::jsonb, ?, ?, now())
                        ON CONFLICT DO NOTHING
                        """)
                .params(orderId, orderNumber, jsonMapper.writeValueAsString(items), simulateRejection, status.name())
                .update();
    }

    public boolean updateStatus(UUID orderId, TicketStatus currentStatus, TicketStatus newStatus) {
        int updated = jdbcClient.sql("""
                        UPDATE ticket SET status = ?, next_step_at = NULL, updated_at = now()
                        WHERE order_id = ? AND status = ?
                        """)
                .params(newStatus.name(), orderId, currentStatus.name())
                .update();
        return updated == 1;
    }

    public boolean startStep(UUID orderId, TicketStatus currentStatus, TicketStatus newStatus, Duration stepTime) {
        int updated = jdbcClient.sql("""
                        UPDATE ticket
                        SET status = ?, next_step_at = now() + ? * interval '1 millisecond', updated_at = now()
                        WHERE order_id = ? AND status = ?
                        """)
                .params(newStatus.name(), stepTime.toMillis(), orderId, currentStatus.name())
                .update();
        return updated == 1;
    }

    public Optional<Ticket> findTicket(UUID orderId) {
        return jdbcClient.sql(SELECT_TICKET + "WHERE order_id = ?")
                .param(orderId)
                .query(this::mapTicket)
                .optional();
    }

    public List<Ticket> lockDueTickets(int limit) {
        return jdbcClient.sql(SELECT_TICKET + """
                        WHERE next_step_at <= now()
                        ORDER BY next_step_at
                        LIMIT ?
                        FOR UPDATE SKIP LOCKED
                        """)
                .param(limit)
                .query(this::mapTicket)
                .list();
    }

    private Ticket mapTicket(ResultSet resultSet, int rowNumber) throws SQLException {
        return new Ticket(
                resultSet.getObject("order_id", UUID.class),
                resultSet.getLong("order_number"),
                jsonMapper.readValue(resultSet.getString("items"), ITEMS_TYPE),
                resultSet.getBoolean("simulate_rejection"),
                TicketStatus.valueOf(resultSet.getString("status")),
                resultSet.getObject("updated_at", OffsetDateTime.class).toInstant());
    }
}
