package com.example.luckydraw.service;

import com.example.luckydraw.config.LuckyDrawProperties;
import com.example.luckydraw.dto.CampaignResponse;
import com.example.luckydraw.dto.PrizeResponse;
import com.example.luckydraw.repository.CampaignRepository;
import com.example.luckydraw.repository.PlayerRepository;
import com.example.luckydraw.repository.PrizeRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CampaignService {

    private final CampaignRepository campaignRepository;
    private final PrizeRepository prizeRepository;
    private final PlayerRepository playerRepository;
    private final LuckyDrawProperties luckyDrawProperties;
    private final Clock clock;

    CampaignService(
            CampaignRepository campaignRepository,
            PrizeRepository prizeRepository,
            PlayerRepository playerRepository,
            LuckyDrawProperties luckyDrawProperties,
            Clock clock) {
        this.campaignRepository = campaignRepository;
        this.prizeRepository = prizeRepository;
        this.playerRepository = playerRepository;
        this.luckyDrawProperties = luckyDrawProperties;
        this.clock = clock;
    }

    @Transactional
    public void loadCampaign() {
        var campaign = luckyDrawProperties.campaign();
        if (!campaignRepository.createCampaign(campaign.name(), campaign.startsAt())) {
            return;
        }
        var prizes = campaign.prizes();
        for (int tier = 0; tier < prizes.size(); tier++) {
            var prize = prizes.get(tier);
            prizeRepository.createPrize(
                    prize.code(), prize.name(), tier, prize.stock(), prize.oddsPerMille(), prize.maxPerPlayer());
        }
        playerRepository.createPlayers(campaign.players(), campaign.spinsPerPlayer());
    }

    public CampaignResponse getCampaign() {
        var campaign = campaignRepository.findCampaign();
        var prizes = prizeRepository.findPrizesByHighestTier().stream()
                .map(prize -> new PrizeResponse(prize.code(), prize.name()))
                .toList();
        return new CampaignResponse(campaign.name(), campaign.startsAt(), clock.instant(), prizes);
    }
}
