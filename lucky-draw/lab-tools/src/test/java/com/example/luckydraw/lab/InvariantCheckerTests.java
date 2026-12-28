package com.example.luckydraw.lab;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class InvariantCheckerTests {

    private static final UUID REQUEST_ID = UUID.randomUUID();

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    private Connection connection;

    @BeforeEach
    void createHealthyData() throws SQLException, IOException {
        connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        execute("DROP SCHEMA public CASCADE");
        execute("CREATE SCHEMA public");
        execute(Files.readString(Path.of(System.getProperty("schema.file"))));
        execute("INSERT INTO prize VALUES ('IPHONE', 'iPhone', 0, 1, 0, 1, 1)");
        execute("INSERT INTO player VALUES ('player-1', 2, 1)");
        insertSpin(REQUEST_ID);
    }

    @AfterEach
    void closeConnection() throws SQLException {
        connection.close();
    }

    @Test
    void passesOnHealthyData() throws SQLException {
        assertThat(failedInvariants(List.of(REQUEST_ID))).isEmpty();
    }

    @Test
    void findsOversoldStock() throws SQLException {
        execute("UPDATE prize SET stock = 0");

        assertThat(failedInvariants(List.of())).containsExactly("N1");
    }

    @Test
    void findsBrokenLedger() throws SQLException {
        execute("UPDATE player SET balance = 2");

        assertThat(failedInvariants(List.of())).containsExactly("N2");
    }

    @Test
    void findsDuplicateRequestAndBrokenPlayerLimit() throws SQLException {
        execute("ALTER TABLE spin DROP CONSTRAINT spin_request_id_key");
        execute("UPDATE prize SET stock = 2");
        execute("UPDATE player SET balance = 0");
        execute("UPDATE prize SET remaining = 0");
        insertSpin(REQUEST_ID);

        assertThat(failedInvariants(List.of())).containsExactly("N3", "F5");
    }

    @Test
    void findsLostSpin() throws SQLException {
        assertThat(failedInvariants(List.of(UUID.randomUUID()))).containsExactly("N4");
    }

    private void insertSpin(UUID requestId) throws SQLException {
        execute("""
                INSERT INTO spin (request_id, player_id, prize_code, balance_after, created_at)
                VALUES ('%s', 'player-1', 'IPHONE', 1, now())
                """.formatted(requestId));
    }

    private void execute(String sql) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private List<String> failedInvariants(List<UUID> answeredRequestIds) throws SQLException {
        return new InvariantChecker().check(connection, answeredRequestIds).stream()
                .filter(result -> !result.passed())
                .map(result -> result.invariant().substring(0, 2))
                .toList();
    }
}
