package com.example.luckydraw.repository;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PlayerRepository {

    private final JdbcClient jdbcClient;

    PlayerRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void createPlayers(int players, int spinsPerPlayer) {
        jdbcClient.sql("""
                        INSERT INTO player (id, starting_spins, balance)
                        SELECT 'player-' || number, ?, ? FROM generate_series(1, ?) AS number
                        """)
                .params(spinsPerPlayer, spinsPerPlayer, players)
                .update();
    }

    public Optional<Integer> findBalance(String playerId) {
        return jdbcClient.sql("SELECT balance FROM player WHERE id = ?")
                .param(playerId)
                .query(Integer.class)
                .optional();
    }

    public Optional<Integer> lockBalance(String playerId) {
        return jdbcClient.sql("SELECT balance FROM player WHERE id = ? FOR UPDATE")
                .param(playerId)
                .query(Integer.class)
                .optional();
    }

    public void updateBalance(String playerId, int balance) {
        jdbcClient.sql("UPDATE player SET balance = ? WHERE id = ?")
                .params(balance, playerId)
                .update();
    }
}
