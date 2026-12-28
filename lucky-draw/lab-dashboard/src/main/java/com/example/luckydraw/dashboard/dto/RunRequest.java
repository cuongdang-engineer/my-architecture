package com.example.luckydraw.dashboard.dto;

import jakarta.validation.constraints.NotBlank;

public record RunRequest(@NotBlank String scenarioId) {
}
