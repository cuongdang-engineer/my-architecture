package com.example.luckydraw.repository;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PrizeRepository {

    private final JdbcClient jdbcClient;

    PrizeRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void createPrize(String code, String name, int tier, int stock, int oddsPerMille, Integer maxPerPlayer) {
        jdbcClient.sql("""
                        INSERT INTO prize (code, name, tier, stock, remaining, odds_per_mille, max_per_player)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """)
                .params(code, name, tier, stock, stock, oddsPerMille, maxPerPlayer)
                .update();
    }

    public List<Prize> findPrizesByHighestTier() {
        return jdbcClient.sql("SELECT code, name, odds_per_mille, max_per_player FROM prize ORDER BY tier")
                .query((resultSet, rowNumber) -> new Prize(
                        resultSet.getString("code"),
                        resultSet.getString("name"),
                        resultSet.getInt("odds_per_mille"),
                        resultSet.getObject("max_per_player", Integer.class)))
                .list();
    }

    public boolean takeOne(String code) {
        return jdbcClient.sql("UPDATE prize SET remaining = remaining - 1 WHERE code = ? AND remaining > 0")
                .param(code)
                .update() == 1;
    }
}
