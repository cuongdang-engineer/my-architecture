package com.example.luckydraw.dashboard.service;

import com.example.luckydraw.dashboard.config.LabProperties;
import com.example.luckydraw.dashboard.config.Scenario;
import com.example.luckydraw.dashboard.dto.RunResult;
import com.example.luckydraw.dashboard.dto.RunSummary;
import com.example.luckydraw.dashboard.dto.ScenarioResponse;
import com.example.luckydraw.dashboard.repository.RunResultRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ResultService {

    private final RunResultRepository runResultRepository;
    private final LabProperties labProperties;

    ResultService(RunResultRepository runResultRepository, LabProperties labProperties) {
        this.runResultRepository = runResultRepository;
        this.labProperties = labProperties;
    }

    public List<ScenarioResponse> getScenarios() {
        var results = runResultRepository.findResultsNewestFirst();
        return labProperties.scenarios().stream()
                .map(scenario -> buildScenarioResponse(scenario, results))
                .toList();
    }

    public List<RunSummary> getRuns() {
        return runResultRepository.findResultsNewestFirst().stream()
                .map(this::buildSummary)
                .toList();
    }

    public RunResult getRun(String runId) {
        return runResultRepository.findResult(runId)
                .orElseThrow(() -> new LabException(HttpStatus.NOT_FOUND, "The run does not exist"));
    }

    private ScenarioResponse buildScenarioResponse(Scenario scenario, List<RunResult> results) {
        var lastRun = results.stream()
                .filter(result -> result.scenarioId().equals(scenario.id()))
                .findFirst()
                .map(this::buildSummary)
                .orElse(null);
        return new ScenarioResponse(scenario.id(), scenario.name(), scenario.requirement(), scenario.description(),
                scenario.instances(), scenario.rate(), scenario.seconds(), scenario.expectation().name(), lastRun);
    }

    private RunSummary buildSummary(RunResult result) {
        return new RunSummary(result.runId(), result.level(), result.scenarioId(), result.scenarioName(),
                result.startedAt(), result.passed(), result.answeredPerSecond(), result.p99Millis());
    }
}
