package com.example.luckydraw.dashboard.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("lab")
public record LabProperties(
        @NotBlank String level,
        @NotBlank String apiDocsOrigin,
        @NotNull Path appJar,
        @NotNull Path resultsDirectory,
        @Min(1024) int instanceBasePort,
        @NotNull List<@NotBlank String> instanceJvmOptions,
        @NotNull Duration startTimeout,
        @Min(1) int warmupRate,
        @Min(1) int warmupSeconds,
        @Min(1) int players,
        @NotNull @Valid Database database,
        @NotEmpty List<@Valid Scenario> scenarios) {

    public record Database(
            @NotBlank String adminUrl,
            @NotBlank String url,
            @Pattern(regexp = "[a-z_]+") @NotBlank String name,
            @NotBlank String username,
            @NotBlank String password) {
    }
}
