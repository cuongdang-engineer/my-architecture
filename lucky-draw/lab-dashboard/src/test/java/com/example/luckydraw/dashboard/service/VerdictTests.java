package com.example.luckydraw.dashboard.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.luckydraw.dashboard.config.Expectation;
import com.example.luckydraw.dashboard.config.Scenario;
import com.example.luckydraw.dashboard.dto.CheckResult;
import com.example.luckydraw.lab.LoadReport;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VerdictTests {

    @Test
    void passesWhenEverySpinIsAnswered() {
        assertThat(judge(Expectation.ALL_ANSWERED, Map.of("HTTP 200", 10L), List.of())).isEmpty();
    }

    @Test
    void acceptsOnlyA503AsRejection() {
        assertThat(judge(Expectation.FAST_REJECTION, Map.of("HTTP 200", 5L, "HTTP 503", 5L), List.of())).isEmpty();
        assertThat(judge(Expectation.FAST_REJECTION, Map.of("HTTP 200", 5L, "ConnectException", 2L), List.of()))
                .containsExactly("2 spins failed without a 503");
    }

    @Test
    void failsOnABrokenInvariantEvenWhenOnlyMeasuring() {
        var checks = List.of(new CheckResult("N1", false, List.of("oversold")));

        assertThat(judge(Expectation.MEASURE, Map.of("HTTP 200", 1L), checks)).containsExactly("Broken: N1");
    }

    private List<String> judge(Expectation expectation, Map<String, Long> outcomes, List<CheckResult> checks) {
        var scenario = new Scenario("id", "name", "N1", "description", 1, 1, 1, 1, 1, false, expectation, null);
        var report = new LoadReport(10, 1, outcomes, 1, 1, Set.of());
        return Verdict.findFailureReasons(scenario, report, checks);
    }
}
