package com.example.luckydraw.dashboard.dto;

import java.util.List;

public record RunStatus(
        boolean running,
        String phase,
        String scenarioId,
        String runId,
        String error,
        List<Sample> samples) {
}
