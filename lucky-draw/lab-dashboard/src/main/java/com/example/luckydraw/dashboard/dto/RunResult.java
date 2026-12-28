package com.example.luckydraw.dashboard.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record RunResult(
        String runId,
        String level,
        String scenarioId,
        String scenarioName,
        int instances,
        int rate,
        int seconds,
        Instant startedAt,
        boolean passed,
        List<String> failureReasons,
        long sent,
        double answeredPerSecond,
        double p50Millis,
        double p99Millis,
        Map<String, Long> outcomes,
        int peakLockWaiting,
        String lockedQuery,
        List<CheckResult> checks,
        List<PrizeStock> prizes,
        List<Sample> samples) {
}
