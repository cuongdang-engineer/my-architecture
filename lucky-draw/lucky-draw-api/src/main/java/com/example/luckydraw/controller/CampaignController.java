package com.example.luckydraw.controller;

import com.example.luckydraw.dto.CampaignResponse;
import com.example.luckydraw.service.CampaignService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CampaignController {

    private final CampaignService campaignService;

    CampaignController(CampaignService campaignService) {
        this.campaignService = campaignService;
    }

    @GetMapping("/campaign")
    CampaignResponse getCampaign() {
        return campaignService.getCampaign();
    }
}
