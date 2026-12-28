package com.example.luckydraw.repository;

import java.time.Instant;
import java.util.UUID;

public record Spin(
        long id,
        UUID requestId,
        String playerId,
        String prizeCode,
        String prizeName,
        int balanceAfter,
        Instant createdAt) {
}
