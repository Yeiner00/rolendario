package com.example;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Estadísticas del benchmark: compartido por unit tests y androidTest, fuera del APK de la app. */
public final class GestureFrameStats {
    private final List<Double> frames = new ArrayList<>();
    private final List<Double> layouts = new ArrayList<>();
    private final List<Double> overruns = new ArrayList<>();
    private int droppedReports;
    private int invalidReports;
    private int deadlineFrames;
    private int misses;
    private double minRefreshRate = Double.POSITIVE_INFINITY;
    private double maxRefreshRate;

    public synchronized void record(long totalNanos, long layoutNanos, long deadlineNanos,
                                    float refreshRate, int dropped) {
        droppedReports += Math.max(0, dropped);
        boolean validRate = Float.isFinite(refreshRate) && refreshRate > 0f;
        long budget = deadlineNanos > 0 ? deadlineNanos : validRate ? Math.round(1_000_000_000d / refreshRate) : 0;
        if (totalNanos < 0 || layoutNanos < 0 || budget <= 0) {
            invalidReports++;
            return;
        }
        frames.add(totalNanos / 1_000_000d);
        layouts.add(layoutNanos / 1_000_000d);
        overruns.add((totalNanos - budget) / 1_000_000d);
        if (deadlineNanos > 0) deadlineFrames++;
        if (totalNanos >= budget) misses++;
        if (validRate) {
            minRefreshRate = Math.min(minRefreshRate, refreshRate);
            maxRefreshRate = Math.max(maxRefreshRate, refreshRate);
        }
    }

    public synchronized Summary summarize() {
        if (frames.isEmpty()) throw new IllegalStateException("No valid frame reports");
        String source = deadlineFrames == frames.size() ? "deadline" : deadlineFrames == 0 ? "refresh_rate" : "mixed";
        return new Summary(frames.size(), misses, droppedReports, invalidReports, source,
            percentile(frames, .50), percentile(frames, .90), percentile(frames, .95),
            percentile(layouts, .95), percentile(overruns, .95),
            Double.isFinite(minRefreshRate) ? minRefreshRate : 0d, maxRefreshRate);
    }

    private static double percentile(List<Double> values, double p) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get((int) ((sorted.size() - 1) * p));
    }

    public static final class Summary {
        public final int frames, deadlineMisses, droppedReports, invalidReports;
        public final String budgetSource;
        public final double p50, p90, p95, layoutP95, overrunP95, refreshRateMin, refreshRateMax;

        Summary(int frames, int misses, int dropped, int invalid, String source,
                double p50, double p90, double p95, double layout, double overrun, double minRate, double maxRate) {
            this.frames = frames; deadlineMisses = misses; droppedReports = dropped; invalidReports = invalid;
            budgetSource = source; this.p50 = p50; this.p90 = p90; this.p95 = p95;
            layoutP95 = layout; overrunP95 = overrun; refreshRateMin = minRate; refreshRateMax = maxRate;
        }

        public String format() {
            return String.format(Locale.US,
                "frames=%d p50=%.3f p90=%.3f p95=%.3f layoutP95=%.3f overrunP95=%.3f " +
                "deadlineMisses=%d budgetSource=%s refreshRateMin=%.2f refreshRateMax=%.2f droppedReports=%d invalidReports=%d",
                frames, p50, p90, p95, layoutP95, overrunP95, deadlineMisses,
                budgetSource, refreshRateMin, refreshRateMax, droppedReports, invalidReports);
        }
    }
}
