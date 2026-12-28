package com.example.luckydraw.lab;

import java.util.List;

public final class Percentiles {

    private static final double NANOS_PER_MILLI = 1_000_000.0;

    private Percentiles() {
    }

    public static double millis(List<Long> sortedNanos, int percent) {
        if (sortedNanos.isEmpty()) {
            return 0;
        }
        int index = Math.max(0, (int) Math.ceil(sortedNanos.size() * percent / 100.0) - 1);
        return sortedNanos.get(index) / NANOS_PER_MILLI;
    }
}
