package com.example.luckydraw.dashboard.controller;

import com.example.luckydraw.dashboard.dto.RunRequest;
import com.example.luckydraw.dashboard.dto.RunResult;
import com.example.luckydraw.dashboard.dto.RunStatus;
import com.example.luckydraw.dashboard.dto.RunSummary;
import com.example.luckydraw.dashboard.dto.ScenarioResponse;
import com.example.luckydraw.dashboard.service.ResultService;
import com.example.luckydraw.dashboard.service.RunService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/lab")
public class LabController {

    private final ResultService resultService;
    private final RunService runService;

    LabController(ResultService resultService, RunService runService) {
        this.resultService = resultService;
        this.runService = runService;
    }

    @GetMapping("/scenarios")
    List<ScenarioResponse> getScenarios() {
        return resultService.getScenarios();
    }

    @PostMapping("/runs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    RunStatus startRun(@Valid @RequestBody RunRequest request) {
        return runService.startRun(request.scenarioId());
    }

    @GetMapping("/runs/current")
    RunStatus getStatus() {
        return runService.getStatus();
    }

    @GetMapping("/runs")
    List<RunSummary> getRuns() {
        return resultService.getRuns();
    }

    @GetMapping("/runs/{runId}")
    RunResult getRun(@PathVariable String runId) {
        return resultService.getRun(runId);
    }
}
