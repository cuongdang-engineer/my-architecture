package com.example.luckydraw.lab;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record LoadReport(
        long sent,
        double elapsedSeconds,
        Map<String, Long> outcomes,
        double p50Millis,
        double p99Millis,
        Set<UUID> answeredRequestIds) {
}
