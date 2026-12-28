package com.example.luckydraw;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "lucky-draw.campaign.players=20")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LuckyDrawApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void resetData() {
        jdbcClient.sql("DELETE FROM spin").update();
        jdbcClient.sql("UPDATE player SET balance = starting_spins").update();
        jdbcClient.sql("UPDATE prize SET remaining = stock, odds_per_mille = 0").update();
        jdbcClient.sql("UPDATE campaign SET starts_at = now() - interval '1 hour'").update();
    }

    @Test
    void takesOneSpinAndRecordsTheResult() throws Exception {
        alwaysDraw("VOUCHER_50K");

        spin("player-1", UUID.randomUUID())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.prize.code").value("VOUCHER_50K"))
                .andExpect(jsonPath("$.balance").value(19));

        mockMvc.perform(get("/players/player-1"))
                .andExpect(jsonPath("$.balance").value(19))
                .andExpect(jsonPath("$.spins.length()").value(1));
        assertThat(count("SELECT stock - remaining FROM prize WHERE code = 'VOUCHER_50K'")).isEqualTo(1);
    }

    @Test
    void returnsTheSameResultForConcurrentRetries() throws Exception {
        alwaysDraw("VOUCHER_50K");
        var requestId = UUID.randomUUID();

        var bodies = runConcurrently(5, () -> spin("player-1", requestId)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());

        assertThat(bodies.stream().distinct()).hasSize(1);
        assertThat(count("SELECT count(*) FROM spin")).isEqualTo(1);
        assertThat(count("SELECT balance FROM player WHERE id = 'player-1'")).isEqualTo(19);
    }

    @Test
    void rejectsSpinBeforeTheStart() throws Exception {
        jdbcClient.sql("UPDATE campaign SET starts_at = now() + interval '1 hour'").update();

        spin("player-1", UUID.randomUUID())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_STARTED"));

        assertThat(count("SELECT count(*) FROM spin")).isZero();
    }

    @Test
    void rejectsSpinWithoutBalance() throws Exception {
        jdbcClient.sql("UPDATE player SET balance = 0 WHERE id = 'player-1'").update();

        spin("player-1", UUID.randomUUID())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NO_SPINS_LEFT"));
    }

    @Test
    void rejectsUnknownPlayer() throws Exception {
        spin("nobody", UUID.randomUUID())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAYER_NOT_FOUND"));
    }

    @Test
    void rejectsRequestIdOfAnotherPlayer() throws Exception {
        var requestId = UUID.randomUUID();
        spin("player-1", requestId).andExpect(status().isOk());

        spin("player-2", requestId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REQUEST_ID_CONFLICT"));
    }

    @Test
    void givesTheNextTierAfterThePlayerLimit() throws Exception {
        alwaysDraw("IPHONE");

        spin("player-1", UUID.randomUUID()).andExpect(jsonPath("$.prize.code").value("IPHONE"));
        spin("player-1", UUID.randomUUID()).andExpect(jsonPath("$.prize.code").value("VOUCHER_500K"));
    }

    @Test
    void neverAwardsMoreThanTheStock() throws Exception {
        alwaysDraw("VOUCHER_500K");
        jdbcClient.sql("UPDATE prize SET remaining = 3 WHERE code = 'VOUCHER_500K'").update();
        jdbcClient.sql("UPDATE prize SET remaining = 0 WHERE code IN ('VOUCHER_50K', 'VOUCHER_20K')").update();

        runConcurrently(20, () -> spin("player-" + (1 + Math.abs(UUID.randomUUID().hashCode() % 20)), UUID.randomUUID())
                .andExpect(status().isOk()));

        assertThat(count("SELECT count(*) FROM spin WHERE prize_code = 'VOUCHER_500K'")).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM spin WHERE prize_code IS NULL")).isEqualTo(17);
    }

    private void alwaysDraw(String prizeCode) {
        jdbcClient.sql("UPDATE prize SET odds_per_mille = 1000 WHERE code = ?").param(prizeCode).update();
    }

    private ResultActions spin(String playerId, UUID requestId) throws Exception {
        return mockMvc.perform(post("/players/{playerId}/spins", playerId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestId\":\"" + requestId + "\"}"));
    }

    private int count(String sql) {
        return jdbcClient.sql(sql).query(Integer.class).single();
    }

    private <T> ArrayList<T> runConcurrently(int times, Callable<T> task) throws Exception {
        var results = new ArrayList<T>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var tasks = new ArrayList<Callable<T>>();
            for (int index = 0; index < times; index++) {
                tasks.add(task);
            }
            for (var future : executor.invokeAll(tasks)) {
                results.add(future.get());
            }
        }
        return results;
    }
}
