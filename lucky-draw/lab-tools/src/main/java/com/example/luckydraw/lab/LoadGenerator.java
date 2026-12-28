package com.example.luckydraw.lab;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;

public final class LoadGenerator {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private static final int SUCCESS_STATUS = 200;

    private final HttpClient httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final Map<String, LongAdder> outcomes = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<Long> latencies = new ConcurrentLinkedQueue<>();
    private final Set<UUID> answeredRequestIds = ConcurrentHashMap.newKeySet();
    private final LoadPlan plan;
    private final LoadListener listener;

    private LoadGenerator(LoadPlan plan, LoadListener listener) {
        this.plan = plan;
        this.listener = listener;
    }

    public static LoadReport run(LoadPlan plan, LoadListener listener) {
        return new LoadGenerator(plan, listener).send();
    }

    private LoadReport send() {
        long total = (long) plan.rate() * plan.seconds();
        long interval = NANOS_PER_SECOND / plan.rate();
        long start = System.nanoTime();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (long index = 0; index < total && !Thread.currentThread().isInterrupted(); index++) {
                long scheduledAt = start + index * interval;
                while (System.nanoTime() < scheduledAt) {
                    LockSupport.parkNanos(scheduledAt - System.nanoTime());
                }
                var playerId = "player-" + ThreadLocalRandom.current().nextInt(1, plan.players() + 1);
                var requestId = UUID.randomUUID();
                for (int copy = 0; copy < plan.copies(); copy++) {
                    var url = plan.urls().get((int) ((index + copy) % plan.urls().size()));
                    executor.submit(() -> sendSpin(url, playerId, requestId, scheduledAt));
                }
            }
        }
        return buildReport(total * plan.copies(), (double) (System.nanoTime() - start) / NANOS_PER_SECOND);
    }

    private void sendSpin(String url, String playerId, UUID requestId, long scheduledAt) {
        var request = HttpRequest.newBuilder(URI.create(url + "/players/" + playerId + "/spins"))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"requestId\":\"" + requestId + "\"}"))
                .build();
        try {
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            long latency = System.nanoTime() - scheduledAt;
            latencies.add(latency);
            if (response.statusCode() == SUCCESS_STATUS) {
                answeredRequestIds.add(requestId);
            }
            record("HTTP " + response.statusCode(), response.statusCode() == SUCCESS_STATUS, latency);
        } catch (IOException exception) {
            record(exception.getClass().getSimpleName(), false, System.nanoTime() - scheduledAt);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private void record(String outcome, boolean answered, long latencyNanos) {
        outcomes.computeIfAbsent(outcome, key -> new LongAdder()).increment();
        listener.onCompleted(answered, latencyNanos);
    }

    private LoadReport buildReport(long sent, double elapsedSeconds) {
        var sorted = new ArrayList<>(latencies);
        Collections.sort(sorted);
        var totals = new TreeMap<String, Long>();
        outcomes.forEach((outcome, total) -> totals.put(outcome, total.sum()));
        return new LoadReport(
                sent,
                elapsedSeconds,
                totals,
                Percentiles.millis(sorted, 50),
                Percentiles.millis(sorted, 99),
                Set.copyOf(answeredRequestIds));
    }
}
