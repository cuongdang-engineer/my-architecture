package com.example.luckydraw.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SpinRequest(@NotNull UUID requestId) {
}
