package com.example.luckydraw.lab;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public final class InvariantChecker {

    private static final String STOCK_SQL = """
            SELECT prize.code || ': stock ' || prize.stock || ', remaining ' || prize.remaining
                   || ', awarded ' || count(spin.id)
            FROM prize LEFT JOIN spin ON spin.prize_code = prize.code
            GROUP BY prize.code
            HAVING count(spin.id) > prize.stock OR prize.stock - prize.remaining <> count(spin.id)
            """;

    private static final String LEDGER_SQL = """
            SELECT player.id || ': starting ' || player.starting_spins || ', spins ' || count(spin.id)
                   || ', balance ' || player.balance
            FROM player LEFT JOIN spin ON spin.player_id = player.id
            GROUP BY player.id
            HAVING player.starting_spins - count(spin.id) <> player.balance
            LIMIT 10
            """;

    private static final String DUPLICATE_SQL = """
            SELECT request_id || ': ' || count(*) || ' spins'
            FROM spin
            GROUP BY request_id
            HAVING count(*) > 1
            LIMIT 10
            """;

    private static final String PLAYER_LIMIT_SQL = """
            SELECT spin.player_id || ': ' || count(*) || ' x ' || prize.code
            FROM spin JOIN prize ON prize.code = spin.prize_code
            WHERE prize.max_per_player IS NOT NULL
            GROUP BY spin.player_id, prize.code
            HAVING count(*) > prize.max_per_player
            LIMIT 10
            """;

    private static final String LOST_SQL = """
            SELECT answered.request_id || ' was answered but is not stored'
            FROM unnest(?) AS answered(request_id)
            LEFT JOIN spin ON spin.request_id = answered.request_id
            WHERE spin.id IS NULL
            LIMIT 10
            """;

    public record Result(String invariant, List<String> violations) {

        public boolean passed() {
            return violations.isEmpty();
        }
    }

    public List<Result> check(Connection connection, Collection<UUID> answeredRequestIds) throws SQLException {
        return List.of(
                new Result("N1 never award more than the stock", query(connection, STOCK_SQL)),
                new Result("N2 the ledger adds up", query(connection, LEDGER_SQL)),
                new Result("N3 a request runs at most once", query(connection, DUPLICATE_SQL)),
                new Result("N4 an answered spin is never lost", findLost(connection, answeredRequestIds)),
                new Result("F5 player limits hold", query(connection, PLAYER_LIMIT_SQL)));
    }

    private List<String> findLost(Connection connection, Collection<UUID> answeredRequestIds) throws SQLException {
        try (var statement = connection.prepareStatement(LOST_SQL)) {
            statement.setArray(1, connection.createArrayOf("uuid", answeredRequestIds.toArray()));
            try (var resultSet = statement.executeQuery()) {
                return readLines(resultSet);
            }
        }
    }

    private List<String> query(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement();
                var resultSet = statement.executeQuery(sql)) {
            return readLines(resultSet);
        }
    }

    private List<String> readLines(ResultSet resultSet) throws SQLException {
        var lines = new ArrayList<String>();
        while (resultSet.next()) {
            lines.add(resultSet.getString(1));
        }
        return lines;
    }
}
