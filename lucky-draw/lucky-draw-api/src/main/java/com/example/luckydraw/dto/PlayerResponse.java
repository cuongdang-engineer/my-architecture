package com.example.luckydraw.dto;

import java.util.List;

public record PlayerResponse(String playerId, int balance, List<SpinResponse> spins) {
}
