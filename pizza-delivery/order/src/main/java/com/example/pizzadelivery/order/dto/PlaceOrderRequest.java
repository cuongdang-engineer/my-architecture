package com.example.pizzadelivery.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record PlaceOrderRequest(
        @NotNull UUID requestId,
        @NotNull @Size(min = 1, max = 20) List<@NotNull @Valid Item> items,
        @NotBlank @Size(max = 200) String deliveryAddress,
        SimulatedFailure simulateFailure) {

    public PlaceOrderRequest {
        simulateFailure = Objects.requireNonNullElse(simulateFailure, SimulatedFailure.NONE);
    }

    public record Item(@NotBlank String productCode, @Min(1) @Max(20) int quantity) {
    }
}
