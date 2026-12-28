package com.example.luckydraw.dashboard.service;

import com.example.luckydraw.dashboard.dto.Sample;
import com.example.luckydraw.dashboard.repository.LockWait;
import com.example.luckydraw.lab.LoadListener;
import com.example.luckydraw.lab.Percentiles;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

class RunRecorder implements LoadListener {

    private final long startNanos = System.nanoTime();
    private final List<Bucket> buckets = new ArrayList<>();
    private int peakLockWaiting;
    private String lockedQuery;

    private static final class Bucket {
        private final List<Long> latencies = new ArrayList<>();
        private long answered;
        private long failed;
        private int lockWaiting;
    }

    @Override
    public synchronized void onCompleted(boolean answered, long latencyNanos) {
        var bucket = currentBucket();
        if (answered) {
            bucket.answered++;
            bucket.latencies.add(latencyNanos);
        } else {
            bucket.failed++;
        }
    }

    synchronized void recordLockWait(LockWait lockWait) {
        var bucket = currentBucket();
        bucket.lockWaiting = Math.max(bucket.lockWaiting, lockWait.sessions());
        if (lockWait.sessions() > peakLockWaiting) {
            peakLockWaiting = lockWait.sessions();
            lockedQuery = lockWait.query();
        }
    }

    synchronized List<Sample> samples() {
        var samples = new ArrayList<Sample>();
        for (int second = 0; second < buckets.size(); second++) {
            var bucket = buckets.get(second);
            var latencies = new ArrayList<>(bucket.latencies);
            Collections.sort(latencies);
            samples.add(new Sample(second + 1, bucket.answered, bucket.failed,
                    Percentiles.millis(latencies, 99), bucket.lockWaiting));
        }
        return samples;
    }

    synchronized int peakLockWaiting() {
        return peakLockWaiting;
    }

    synchronized String lockedQuery() {
        return lockedQuery;
    }

    private Bucket currentBucket() {
        int second = (int) TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startNanos);
        while (buckets.size() <= second) {
            buckets.add(new Bucket());
        }
        return buckets.get(second);
    }
}
