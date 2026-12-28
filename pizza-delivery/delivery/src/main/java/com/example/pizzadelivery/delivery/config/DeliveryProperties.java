package com.example.pizzadelivery.delivery.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("delivery")
public record DeliveryProperties(
        @NotNull @DurationMin Duration collectionTime,
        @NotNull @DurationMin Duration travelTime,
        @NotNull @DurationMin(millis = 10) Duration stepPollInterval,
        @Min(1) int stepBatchSize) {
}
