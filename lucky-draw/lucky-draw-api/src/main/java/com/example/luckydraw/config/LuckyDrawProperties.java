package com.example.luckydraw.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("lucky-draw")
public record LuckyDrawProperties(
        @NotBlank String apiDocsOrigin,
        @DefaultValue("20") @Min(1) int historySize,
        @NotNull @Valid Campaign campaign) {

    public record Campaign(
            @NotBlank String name,
            @NotNull Instant startsAt,
            @Min(1) int players,
            @Min(1) int spinsPerPlayer,
            @NotEmpty List<@Valid Prize> prizes) {

        @AssertTrue(message = "the odds of all prizes must not exceed 1000 per mille")
        public boolean isTotalOddsValid() {
            return prizes == null || prizes.stream().mapToInt(Prize::oddsPerMille).sum() <= 1000;
        }
    }

    public record Prize(
            @NotBlank String code,
            @NotBlank String name,
            @Min(0) int stock,
            @Min(0) int oddsPerMille,
            @Min(1) Integer maxPerPlayer) {
    }
}
