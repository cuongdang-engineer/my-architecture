package com.example.luckydraw.dashboard.dto;

public record ScenarioResponse(
        String id,
        String name,
        String requirement,
        String description,
        int instances,
        int rate,
        int seconds,
        String expectation,
        RunSummary lastRun) {
}
