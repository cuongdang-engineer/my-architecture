package com.example.luckydraw.dashboard.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.bind.DefaultValue;

public record Scenario(
        @NotBlank String id,
        @NotBlank String name,
        @NotBlank String requirement,
        @NotBlank String description,
        @Min(1) @Max(8) int instances,
        @Min(1) int rate,
        @Min(1) int seconds,
        @DefaultValue("1") @Min(1) int copies,
        @DefaultValue("1") @Min(1) int stockDivisor,
        boolean killInstance,
        @NotNull Expectation expectation,
        @Min(1) Integer p99LimitMillis) {
}
