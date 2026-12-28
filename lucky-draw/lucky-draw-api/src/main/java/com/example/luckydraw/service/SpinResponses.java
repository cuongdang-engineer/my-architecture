package com.example.luckydraw.service;

import com.example.luckydraw.dto.PrizeResponse;
import com.example.luckydraw.dto.SpinResponse;
import com.example.luckydraw.repository.Spin;

final class SpinResponses {

    private SpinResponses() {
    }

    static SpinResponse toResponse(Spin spin) {
        var prize = spin.prizeCode() == null ? null : new PrizeResponse(spin.prizeCode(), spin.prizeName());
        return new SpinResponse(spin.id(), spin.requestId(), prize, spin.balanceAfter(), spin.createdAt());
    }
}
