package com.example.luckydraw.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SpinRepository {

    private static final String SELECT_SPIN = """
            SELECT spin.id, spin.request_id, spin.player_id, spin.prize_code, prize.name AS prize_name,
                   spin.balance_after, spin.created_at
            FROM spin
            LEFT JOIN prize ON prize.code = spin.prize_code
            """;

    private final JdbcClient jdbcClient;

    SpinRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public long saveSpin(UUID requestId, String playerId, String prizeCode, int balanceAfter, Instant createdAt) {
        return jdbcClient.sql("""
                        INSERT INTO spin (request_id, player_id, prize_code, balance_after, created_at)
                        VALUES (?, ?, ?, ?, ?)
                        RETURNING id
                        """)
                .params(requestId, playerId, prizeCode, balanceAfter,
                        OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
                .query(Long.class)
                .single();
    }

    public Optional<Spin> findSpinByRequestId(UUID requestId) {
        return jdbcClient.sql(SELECT_SPIN + "WHERE spin.request_id = ?")
                .param(requestId)
                .query(this::mapSpin)
                .optional();
    }

    public List<Spin> findLatestSpins(String playerId, int limit) {
        return jdbcClient.sql(SELECT_SPIN + "WHERE spin.player_id = ? ORDER BY spin.id DESC LIMIT ?")
                .params(playerId, limit)
                .query(this::mapSpin)
                .list();
    }

    public int countAwards(String playerId, String prizeCode) {
        return jdbcClient.sql("SELECT count(*) FROM spin WHERE player_id = ? AND prize_code = ?")
                .params(playerId, prizeCode)
                .query(Integer.class)
                .single();
    }

    private Spin mapSpin(ResultSet resultSet, int rowNumber) throws SQLException {
        return new Spin(
                resultSet.getLong("id"),
                resultSet.getObject("request_id", UUID.class),
                resultSet.getString("player_id"),
                resultSet.getString("prize_code"),
                resultSet.getString("prize_name"),
                resultSet.getInt("balance_after"),
                resultSet.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
