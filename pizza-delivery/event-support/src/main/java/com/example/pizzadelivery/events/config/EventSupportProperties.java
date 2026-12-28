package com.example.pizzadelivery.events.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("pizza-delivery.events")
public record EventSupportProperties(
        @NotBlank String topic,
        @NotBlank String deadLetterTopic,
        @NotNull @DurationMin(millis = 10) Duration relayInterval,
        @Min(1) int relayBatchSize,
        @NotNull @Valid Retry retry) {

    public record Retry(
            @Min(0) int maxRetries,
            @NotNull @DurationMin(millis = 1) Duration initialInterval,
            @Min(1) double multiplier,
            @NotNull @DurationMin(millis = 1) Duration databaseUnavailableInterval) {
    }
}
