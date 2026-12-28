package com.example.luckydraw.dto;

import java.time.Instant;
import java.util.UUID;

public record SpinResponse(long spinId, UUID requestId, PrizeResponse prize, int balance, Instant createdAt) {
}
