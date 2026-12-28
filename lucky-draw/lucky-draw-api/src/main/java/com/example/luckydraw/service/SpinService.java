package com.example.luckydraw.service;

import com.example.luckydraw.dto.PrizeResponse;
import com.example.luckydraw.dto.SpinResponse;
import com.example.luckydraw.repository.CampaignRepository;
import com.example.luckydraw.repository.PlayerRepository;
import com.example.luckydraw.repository.Prize;
import com.example.luckydraw.repository.PrizeRepository;
import com.example.luckydraw.repository.Spin;
import com.example.luckydraw.repository.SpinRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SpinService {

    private final CampaignRepository campaignRepository;
    private final PlayerRepository playerRepository;
    private final PrizeRepository prizeRepository;
    private final SpinRepository spinRepository;
    private final PrizeDraw prizeDraw;
    private final Clock clock;

    SpinService(
            CampaignRepository campaignRepository,
            PlayerRepository playerRepository,
            PrizeRepository prizeRepository,
            SpinRepository spinRepository,
            PrizeDraw prizeDraw,
            Clock clock) {
        this.campaignRepository = campaignRepository;
        this.playerRepository = playerRepository;
        this.prizeRepository = prizeRepository;
        this.spinRepository = spinRepository;
        this.prizeDraw = prizeDraw;
        this.clock = clock;
    }

    @Transactional
    public SpinResponse spin(String playerId, UUID requestId) {
        var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (now.isBefore(campaignRepository.findCampaign().startsAt())) {
            throw new LuckyDrawException(LuckyDrawErrorCode.CAMPAIGN_NOT_STARTED);
        }
        int balance = playerRepository.lockBalance(playerId)
                .orElseThrow(() -> new LuckyDrawException(LuckyDrawErrorCode.PLAYER_NOT_FOUND));
        var previousSpin = spinRepository.findSpinByRequestId(requestId);
        if (previousSpin.isPresent()) {
            return replaySpin(playerId, previousSpin.get());
        }
        if (balance == 0) {
            throw new LuckyDrawException(LuckyDrawErrorCode.NO_SPINS_LEFT);
        }
        var prize = awardPrize(playerId);
        int balanceAfter = balance - 1;
        playerRepository.updateBalance(playerId, balanceAfter);
        var prizeCode = prize.map(Prize::code).orElse(null);
        long spinId = spinRepository.saveSpin(requestId, playerId, prizeCode, balanceAfter, now);
        var prizeResponse = prize.map(won -> new PrizeResponse(won.code(), won.name())).orElse(null);
        return new SpinResponse(spinId, requestId, prizeResponse, balanceAfter, now);
    }

    private SpinResponse replaySpin(String playerId, Spin previousSpin) {
        if (!previousSpin.playerId().equals(playerId)) {
            throw new LuckyDrawException(LuckyDrawErrorCode.REQUEST_ID_CONFLICT);
        }
        return SpinResponses.toResponse(previousSpin);
    }

    private Optional<Prize> awardPrize(String playerId) {
        var candidates = prizeDraw.drawCandidates(prizeRepository.findPrizesByHighestTier());
        return candidates.stream()
                .filter(prize -> isWithinPlayerLimit(playerId, prize))
                .filter(prize -> prizeRepository.takeOne(prize.code()))
                .findFirst();
    }

    private boolean isWithinPlayerLimit(String playerId, Prize prize) {
        return prize.maxPerPlayer() == null
                || spinRepository.countAwards(playerId, prize.code()) < prize.maxPerPlayer();
    }
}
