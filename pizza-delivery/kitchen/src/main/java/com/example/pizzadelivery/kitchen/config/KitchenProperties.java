package com.example.pizzadelivery.kitchen.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("kitchen")
public record KitchenProperties(
        @NotNull @DurationMin Duration acceptedTime,
        @NotNull @DurationMin Duration preparationTime,
        @NotNull @DurationMin(millis = 10) Duration stepPollInterval,
        @Min(1) int stepBatchSize) {
}
