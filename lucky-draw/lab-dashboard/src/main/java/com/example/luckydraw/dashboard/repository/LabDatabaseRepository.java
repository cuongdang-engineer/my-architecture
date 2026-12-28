package com.example.luckydraw.dashboard.repository;

import com.example.luckydraw.dashboard.config.LabProperties;
import com.example.luckydraw.dashboard.dto.CheckResult;
import com.example.luckydraw.dashboard.dto.PrizeStock;
import com.example.luckydraw.lab.InvariantChecker;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Repository;

@Repository
public class LabDatabaseRepository {

    private final LabProperties.Database database;
    private final JdbcClient jdbcClient;

    LabDatabaseRepository(LabProperties labProperties) {
        this.database = labProperties.database();
        this.jdbcClient = JdbcClient.create(
                new DriverManagerDataSource(database.url(), database.username(), database.password()));
    }

    public void recreateDatabaseContent() {
        var adminClient = JdbcClient.create(
                new DriverManagerDataSource(database.adminUrl(), database.username(), database.password()));
        boolean exists = adminClient.sql("SELECT count(*) FROM pg_database WHERE datname = ?")
                .param(database.name())
                .query(Integer.class)
                .single() > 0;
        if (!exists) {
            adminClient.sql("CREATE DATABASE " + database.name()).update();
        }
        jdbcClient.sql("DROP TABLE IF EXISTS spin, player, prize, campaign").update();
    }

    public void resetData(int stockDivisor) {
        jdbcClient.sql("TRUNCATE spin RESTART IDENTITY").update();
        jdbcClient.sql("UPDATE player SET balance = starting_spins").update();
        jdbcClient.sql("UPDATE prize SET stock = stock / ?").param(stockDivisor).update();
        jdbcClient.sql("UPDATE prize SET remaining = stock").update();
    }

    public LockWait findLockWait() {
        return jdbcClient.sql("""
                        SELECT count(*) AS sessions,
                               mode() WITHIN GROUP (ORDER BY regexp_replace(query, '\\s+', ' ', 'g')) AS query
                        FROM pg_stat_activity
                        WHERE datname = ? AND wait_event_type = 'Lock'
                        """)
                .param(database.name())
                .query((resultSet, rowNumber) ->
                        new LockWait(resultSet.getInt("sessions"), resultSet.getString("query")))
                .single();
    }

    public List<PrizeStock> findPrizeStocks() {
        return jdbcClient.sql("""
                        SELECT prize.code, prize.name, prize.stock, count(spin.id) AS awarded, prize.remaining
                        FROM prize LEFT JOIN spin ON spin.prize_code = prize.code
                        GROUP BY prize.code
                        ORDER BY prize.tier
                        """)
                .query((resultSet, rowNumber) -> new PrizeStock(
                        resultSet.getString("code"),
                        resultSet.getString("name"),
                        resultSet.getInt("stock"),
                        resultSet.getInt("awarded"),
                        resultSet.getInt("remaining")))
                .list();
    }

    public List<CheckResult> checkInvariants(Set<UUID> answeredRequestIds) {
        try (var connection = DriverManager.getConnection(
                database.url(), database.username(), database.password())) {
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            return new InvariantChecker().check(connection, answeredRequestIds).stream()
                    .map(result -> new CheckResult(result.invariant(), result.passed(), result.violations()))
                    .toList();
        } catch (SQLException exception) {
            throw new IllegalStateException("Cannot check the invariants", exception);
        }
    }
}
