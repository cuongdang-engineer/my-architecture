package com.example.luckydraw.dashboard.repository;

import com.example.luckydraw.dashboard.config.LabProperties;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.springframework.stereotype.Repository;

@Repository
public class AppInstanceRepository {

    private static final Duration HEALTH_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(200);
    private static final Duration STOP_TIMEOUT = Duration.ofSeconds(20);

    private final LabProperties labProperties;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final Map<Integer, Process> processes = new ConcurrentHashMap<>();

    AppInstanceRepository(LabProperties labProperties) {
        this.labProperties = labProperties;
    }

    public List<String> startInstances(int instances) throws IOException, InterruptedException {
        for (int index = 0; index < instances; index++) {
            startInstance(index);
        }
        for (int index = 0; index < instances; index++) {
            waitUntilHealthy(index);
        }
        return IntStream.range(0, instances).mapToObj(this::buildUrl).toList();
    }

    public void startInstance(int index) throws IOException {
        var jar = labProperties.appJar().toAbsolutePath();
        if (Files.notExists(jar)) {
            throw new IllegalStateException("Build the app first, missing " + jar);
        }
        var port = String.valueOf(labProperties.instanceBasePort() + index);
        var java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var command = new ArrayList<String>();
        command.add(java);
        command.addAll(labProperties.instanceJvmOptions());
        command.add("-jar");
        command.add(jar.toString());
        var builder = new ProcessBuilder(command);
        var database = labProperties.database();
        builder.environment().put("SERVER_PORT", port);
        builder.environment().put("DB_URL", database.url());
        builder.environment().put("DB_USERNAME", database.username());
        builder.environment().put("DB_PASSWORD", database.password());
        builder.environment().put("CAMPAIGN_PLAYERS", String.valueOf(labProperties.players()));
        var log = Path.of("build", "lab-instance-" + port + ".log").toAbsolutePath();
        Files.createDirectories(log.getParent());
        builder.redirectErrorStream(true).redirectOutput(log.toFile());
        processes.put(index, builder.start());
    }

    public void killInstance(int index) throws InterruptedException {
        var process = processes.get(index);
        if (process != null) {
            process.destroyForcibly().waitFor();
        }
    }

    @PreDestroy
    public void stopInstances() {
        processes.values().forEach(Process::destroy);
        processes.values().forEach(this::awaitExit);
        processes.clear();
    }

    private void awaitExit(Process process) {
        try {
            if (!process.waitFor(STOP_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        }
    }

    private void waitUntilHealthy(int index) throws InterruptedException {
        long deadline = System.nanoTime() + labProperties.startTimeout().toNanos();
        var request = HttpRequest.newBuilder(URI.create(buildUrl(index) + "/actuator/health"))
                .timeout(HEALTH_TIMEOUT)
                .build();
        while (System.nanoTime() < deadline && processes.get(index).isAlive()) {
            if (isHealthy(request)) {
                return;
            }
            Thread.sleep(POLL_INTERVAL);
        }
        throw new IllegalStateException("Instance " + index + " did not start, see build/lab-instance-*.log");
    }

    private boolean isHealthy(HttpRequest request) throws InterruptedException {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (IOException exception) {
            return false;
        }
    }

    private String buildUrl(int index) {
        return "http://localhost:" + (labProperties.instanceBasePort() + index);
    }
}
