package com.example.luckydraw.dashboard.service;

import com.example.luckydraw.dashboard.config.Scenario;
import com.example.luckydraw.dashboard.dto.CheckResult;
import com.example.luckydraw.lab.LoadReport;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class Verdict {

    private static final String ANSWERED = "HTTP 200";
    private static final String REJECTED = "HTTP 503";

    private Verdict() {
    }

    static List<String> findFailureReasons(Scenario scenario, LoadReport report, List<CheckResult> checks) {
        var reasons = new ArrayList<String>();
        checks.stream()
                .filter(check -> !check.passed())
                .forEach(check -> reasons.add("Broken: " + check.invariant()));
        switch (scenario.expectation()) {
            case ALL_ANSWERED -> addUnexpected(reasons, report, Set.of(ANSWERED), "spins were not answered");
            case FAST_REJECTION -> addUnexpected(
                    reasons, report, Set.of(ANSWERED, REJECTED), "spins failed without a 503");
            case CRASH_SAFE, MEASURE -> {
            }
        }
        if (scenario.p99LimitMillis() != null && report.p99Millis() > scenario.p99LimitMillis()) {
            reasons.add("p99 is above " + scenario.p99LimitMillis() + " ms");
        }
        if (!report.outcomes().containsKey(ANSWERED)) {
            reasons.add("No spin was answered");
        }
        return reasons;
    }

    private static void addUnexpected(List<String> reasons, LoadReport report, Set<String> expected, String message) {
        long unexpected = report.outcomes().entrySet().stream()
                .filter(outcome -> !expected.contains(outcome.getKey()))
                .mapToLong(outcome -> outcome.getValue())
                .sum();
        if (unexpected > 0) {
            reasons.add(unexpected + " " + message);
        }
    }
}
