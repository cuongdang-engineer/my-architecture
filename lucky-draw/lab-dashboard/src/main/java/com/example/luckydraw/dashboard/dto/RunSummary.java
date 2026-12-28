package com.example.luckydraw.dashboard.dto;

import java.time.Instant;

public record RunSummary(
        String runId,
        String level,
        String scenarioId,
        String scenarioName,
        Instant startedAt,
        boolean passed,
        double answeredPerSecond,
        double p99Millis) {
}
