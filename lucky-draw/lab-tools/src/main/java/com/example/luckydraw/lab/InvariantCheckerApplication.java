package com.example.luckydraw.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class InvariantCheckerApplication {

    private InvariantCheckerApplication() {
    }

    public static void main(String[] args) throws IOException, SQLException {
        var arguments = LabArguments.parse(args, Map.of(
                "url", "jdbc:postgresql://localhost:5435/luckydraw",
                "username", "luckydraw",
                "password", "luckydraw",
                "answered", "build/answered-requests.txt"));
        var answeredRequestIds = readRequestIds(Path.of(arguments.text("answered")));
        System.out.printf("answered requests to verify: %d%n", answeredRequestIds.size());
        boolean passed = true;
        try (var connection = DriverManager.getConnection(
                arguments.text("url"), arguments.text("username"), arguments.text("password"))) {
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            for (var result : new InvariantChecker().check(connection, answeredRequestIds)) {
                System.out.println((result.passed() ? "PASS " : "FAIL ") + result.invariant());
                result.violations().forEach(violation -> System.out.println("     " + violation));
                passed &= result.passed();
            }
        }
        if (!passed) {
            System.exit(1);
        }
    }

    private static List<UUID> readRequestIds(Path file) throws IOException {
        if (Files.notExists(file)) {
            return List.of();
        }
        return Files.readAllLines(file).stream().map(UUID::fromString).toList();
    }
}
