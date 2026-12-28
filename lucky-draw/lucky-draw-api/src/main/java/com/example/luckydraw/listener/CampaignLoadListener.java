package com.example.luckydraw.listener;

import com.example.luckydraw.service.CampaignService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class CampaignLoadListener implements ApplicationRunner {

    private final CampaignService campaignService;

    CampaignLoadListener(CampaignService campaignService) {
        this.campaignService = campaignService;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        campaignService.loadCampaign();
    }
}
