package com.example.luckydraw.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CampaignRepository {

    private final JdbcClient jdbcClient;

    CampaignRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public boolean createCampaign(String name, Instant startsAt) {
        return jdbcClient.sql("INSERT INTO campaign (id, name, starts_at) VALUES (1, ?, ?) ON CONFLICT DO NOTHING")
                .params(name, OffsetDateTime.ofInstant(startsAt, ZoneOffset.UTC))
                .update() == 1;
    }

    public Campaign findCampaign() {
        return jdbcClient.sql("SELECT name, starts_at FROM campaign WHERE id = 1")
                .query((resultSet, rowNumber) -> new Campaign(
                        resultSet.getString("name"),
                        resultSet.getObject("starts_at", OffsetDateTime.class).toInstant()))
                .single();
    }
}
