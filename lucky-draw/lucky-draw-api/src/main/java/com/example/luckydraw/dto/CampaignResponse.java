package com.example.luckydraw.dto;

import java.time.Instant;
import java.util.List;

public record CampaignResponse(String name, Instant startsAt, Instant serverTime, List<PrizeResponse> prizes) {
}
