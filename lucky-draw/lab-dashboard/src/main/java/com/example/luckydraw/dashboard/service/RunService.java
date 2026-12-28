package com.example.luckydraw.dashboard.service;

import com.example.luckydraw.dashboard.config.LabProperties;
import com.example.luckydraw.dashboard.config.Scenario;
import com.example.luckydraw.dashboard.dto.RunResult;
import com.example.luckydraw.dashboard.dto.RunStatus;
import com.example.luckydraw.dashboard.dto.Sample;
import com.example.luckydraw.dashboard.repository.AppInstanceRepository;
import com.example.luckydraw.dashboard.repository.LabDatabaseRepository;
import com.example.luckydraw.dashboard.repository.RunResultRepository;
import com.example.luckydraw.lab.LoadGenerator;
import com.example.luckydraw.lab.LoadPlan;
import com.example.luckydraw.lab.LoadReport;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RunService {

    private static final Logger LOG = LoggerFactory.getLogger(RunService.class);
    private static final DateTimeFormatter RUN_ID_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault());
    private static final int SAMPLE_MILLIS = 250;

    private final AppInstanceRepository appInstanceRepository;
    private final LabDatabaseRepository labDatabaseRepository;
    private final RunResultRepository runResultRepository;
    private final LabProperties labProperties;
    private final ExecutorService runExecutor = Executors.newSingleThreadExecutor();

    private boolean running;
    private String phase = "IDLE";
    private String scenarioId;
    private String runId;
    private String error;
    private RunRecorder recorder;

    RunService(
            AppInstanceRepository appInstanceRepository,
            LabDatabaseRepository labDatabaseRepository,
            RunResultRepository runResultRepository,
            LabProperties labProperties) {
        this.appInstanceRepository = appInstanceRepository;
        this.labDatabaseRepository = labDatabaseRepository;
        this.runResultRepository = runResultRepository;
        this.labProperties = labProperties;
    }

    public synchronized RunStatus startRun(String requestedScenarioId) {
        var scenario = labProperties.scenarios().stream()
                .filter(candidate -> candidate.id().equals(requestedScenarioId))
                .findFirst()
                .orElseThrow(() -> new LabException(HttpStatus.NOT_FOUND, "The scenario does not exist"));
        if (running) {
            throw new LabException(HttpStatus.CONFLICT, "A scenario is already running");
        }
        var startedAt = Instant.now();
        running = true;
        phase = "PREPARING";
        scenarioId = scenario.id();
        runId = RUN_ID_FORMAT.format(startedAt) + "-" + scenario.id();
        error = null;
        recorder = null;
        runExecutor.submit(() -> run(scenario, startedAt));
        return getStatus();
    }

    public synchronized RunStatus getStatus() {
        var samples = recorder == null ? List.<Sample>of() : recorder.samples();
        return new RunStatus(running, phase, scenarioId, runId, error, samples);
    }

    @PreDestroy
    void shutDown() {
        runExecutor.shutdownNow();
    }

    private void run(Scenario scenario, Instant startedAt) {
        try {
            runResultRepository.saveResult(execute(scenario, startedAt));
            finish("DONE", null);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            finish("FAILED", "The run was interrupted");
        } catch (Exception exception) {
            LOG.error("Scenario {} failed", scenario.id(), exception);
            finish("FAILED", exception.getMessage());
        } finally {
            appInstanceRepository.stopInstances();
        }
    }

    private RunResult execute(Scenario scenario, Instant startedAt) throws IOException, InterruptedException {
        labDatabaseRepository.recreateDatabaseContent();
        var urls = appInstanceRepository.startInstances(scenario.instances());
        enterPhase("WARMING_UP");
        LoadGenerator.run(
                new LoadPlan(urls, labProperties.warmupRate(), labProperties.warmupSeconds(), labProperties.players(), 1),
                (answered, latencyNanos) -> {
                });
        labDatabaseRepository.resetData(scenario.stockDivisor());
        var runRecorder = startRecording();
        var report = sendLoad(scenario, urls, runRecorder);
        enterPhase("VERIFYING");
        appInstanceRepository.stopInstances();
        return buildResult(scenario, startedAt, report, runRecorder);
    }

    private LoadReport sendLoad(Scenario scenario, List<String> urls, RunRecorder runRecorder)
            throws IOException, InterruptedException {
        var plan = new LoadPlan(urls, scenario.rate(), scenario.seconds(), labProperties.players(), scenario.copies());
        try (var scheduler = Executors.newScheduledThreadPool(2)) {
            var sampler = scheduler.scheduleWithFixedDelay(
                    () -> sampleLocks(runRecorder), 0, SAMPLE_MILLIS, TimeUnit.MILLISECONDS);
            if (scenario.killInstance()) {
                scheduler.schedule(this::restartFirstInstance, scenario.seconds() / 2, TimeUnit.SECONDS);
            }
            try {
                return LoadGenerator.run(plan, runRecorder);
            } finally {
                sampler.cancel(false);
            }
        }
    }

    private void sampleLocks(RunRecorder runRecorder) {
        try {
            runRecorder.recordLockWait(labDatabaseRepository.findLockWait());
        } catch (RuntimeException exception) {
            LOG.warn("Cannot sample lock waits: {}", exception.getMessage());
        }
    }

    private void restartFirstInstance() {
        try {
            appInstanceRepository.killInstance(0);
            appInstanceRepository.startInstance(0);
        } catch (IOException exception) {
            LOG.error("Cannot restart the killed instance", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private RunResult buildResult(Scenario scenario, Instant startedAt, LoadReport report, RunRecorder runRecorder) {
        var checks = labDatabaseRepository.checkInvariants(report.answeredRequestIds());
        var failureReasons = Verdict.findFailureReasons(scenario, report, checks);
        double answeredPerSecond = report.outcomes().getOrDefault("HTTP 200", 0L) / report.elapsedSeconds();
        return new RunResult(
                runId, labProperties.level(), scenario.id(), scenario.name(), scenario.instances(), scenario.rate(),
                scenario.seconds(), startedAt, failureReasons.isEmpty(), failureReasons, report.sent(),
                answeredPerSecond, report.p50Millis(), report.p99Millis(), report.outcomes(),
                runRecorder.peakLockWaiting(), runRecorder.lockedQuery(), checks,
                labDatabaseRepository.findPrizeStocks(), runRecorder.samples());
    }

    private synchronized RunRecorder startRecording() {
        phase = "RUNNING";
        recorder = new RunRecorder();
        return recorder;
    }

    private synchronized void enterPhase(String nextPhase) {
        phase = nextPhase;
    }

    private synchronized void finish(String finalPhase, String failure) {
        running = false;
        phase = finalPhase;
        error = failure;
    }
}
