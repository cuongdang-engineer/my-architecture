package com.example.pizzadelivery.order.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("order")
public record OrderProperties(@NotBlank String apiDocsOrigin, @NotEmpty List<@Valid MenuItem> menu) {

    @AssertTrue(message = "the product codes of the menu must be unique")
    public boolean isMenuUnique() {
        return menu == null || menu.stream().map(MenuItem::code).distinct().count() == menu.size();
    }

    public record MenuItem(@NotBlank String code, @NotBlank String name, @Min(0) int priceCents) {
    }
}
