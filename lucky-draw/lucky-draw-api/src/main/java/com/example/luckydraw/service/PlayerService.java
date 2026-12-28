package com.example.luckydraw.service;

import com.example.luckydraw.config.LuckyDrawProperties;
import com.example.luckydraw.dto.PlayerResponse;
import com.example.luckydraw.repository.PlayerRepository;
import com.example.luckydraw.repository.SpinRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final SpinRepository spinRepository;
    private final LuckyDrawProperties luckyDrawProperties;

    PlayerService(
            PlayerRepository playerRepository,
            SpinRepository spinRepository,
            LuckyDrawProperties luckyDrawProperties) {
        this.playerRepository = playerRepository;
        this.spinRepository = spinRepository;
        this.luckyDrawProperties = luckyDrawProperties;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PlayerResponse getPlayer(String playerId) {
        int balance = playerRepository.findBalance(playerId)
                .orElseThrow(() -> new LuckyDrawException(LuckyDrawErrorCode.PLAYER_NOT_FOUND));
        var spins = spinRepository.findLatestSpins(playerId, luckyDrawProperties.historySize()).stream()
                .map(SpinResponses::toResponse)
                .toList();
        return new PlayerResponse(playerId, balance, spins);
    }
}
