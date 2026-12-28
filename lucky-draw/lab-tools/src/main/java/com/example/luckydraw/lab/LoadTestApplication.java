package com.example.luckydraw.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class LoadTestApplication {

    private LoadTestApplication() {
    }

    public static void main(String[] args) throws IOException {
        var arguments = LabArguments.parse(args, Map.of(
                "url", "http://localhost:8080",
                "rate", "200",
                "seconds", "30",
                "players", "100000",
                "copies", "1",
                "answered", "build/answered-requests.txt"));
        var plan = new LoadPlan(
                List.of(arguments.text("url").split(",")),
                arguments.positiveNumber("rate"),
                arguments.positiveNumber("seconds"),
                arguments.positiveNumber("players"),
                arguments.positiveNumber("copies"));
        var report = LoadGenerator.run(plan, (answered, latencyNanos) -> {
        });
        printReport(report);
        saveAnsweredRequestIds(Path.of(arguments.text("answered")), report);
    }

    private static void printReport(LoadReport report) {
        System.out.printf("sent %d in %.1f s%n", report.sent(), report.elapsedSeconds());
        report.outcomes().forEach((outcome, total) -> System.out.printf("%s: %d%n", outcome, total));
        System.out.printf("answered per second: %.0f%n",
                report.outcomes().getOrDefault("HTTP 200", 0L) / report.elapsedSeconds());
        System.out.printf("p50 %.1f ms, p99 %.1f ms%n", report.p50Millis(), report.p99Millis());
    }

    private static void saveAnsweredRequestIds(Path file, LoadReport report) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, report.answeredRequestIds().stream().map(UUID::toString).toList());
    }
}
