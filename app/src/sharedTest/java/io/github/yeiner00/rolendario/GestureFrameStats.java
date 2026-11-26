package io.github.yeiner00.rolendario;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Estadísticas del benchmark: compartido por unit tests y androidTest, fuera del APK de la app. */
public final class GestureFrameStats {
    // Deliberately loose diagnostic guard, not a jank threshold. Never replace
    // suspect platform deadlines with a nominal refresh budget.
    public static final long MAX_PLAUSIBLE_DEADLINE_NANOS = 100_000_000L;
    private final boolean deadlineExpected;
    private final List<Double> frames = new ArrayList<>();
    private final List<Double> layouts = new ArrayList<>();
    private final List<Double> overruns = new ArrayList<>();
    private final List<Double> rawDeadlines = new ArrayList<>();
    private int droppedReports;
    private int invalidReports;
    private int deadlineFrames;
    private int rejectedDeadlines;
    private int unavailableDeadlines;
    private int misses;
    private double minRefreshRate = Double.POSITIVE_INFINITY;
    private double maxRefreshRate;

    public GestureFrameStats() { this(false); }
    public GestureFrameStats(boolean deadlineExpected) { this.deadlineExpected = deadlineExpected; }

    public synchronized void record(long totalNanos, long layoutNanos, long deadlineNanos,
                                    float refreshRate, int dropped) {
        droppedReports += Math.max(0, dropped);
        boolean validRate = Float.isFinite(refreshRate) && refreshRate > 0f;
        if (deadlineNanos > 0) rawDeadlines.add(deadlineNanos / 1_000_000d);
        boolean suspect = deadlineNanos >= MAX_PLAUSIBLE_DEADLINE_NANOS;
        boolean platformBudget = deadlineNanos > 0 && !suspect;
        if (suspect) rejectedDeadlines++;
        if (deadlineExpected && deadlineNanos <= 0) unavailableDeadlines++;
        long budget = platformBudget ? deadlineNanos : !deadlineExpected && !suspect && validRate
            ? Math.round(1_000_000_000d / refreshRate) : 0;
        if (totalNanos < 0 || layoutNanos < 0 ||
            (!deadlineExpected && !suspect && budget <= 0)) {
            invalidReports++;
            return;
        }
        frames.add(totalNanos / 1_000_000d);
        layouts.add(layoutNanos / 1_000_000d);
        if (budget > 0) {
            overruns.add((totalNanos - budget) / 1_000_000d);
            if (platformBudget) deadlineFrames++;
            if (totalNanos >= budget) misses++;
        }
        if (validRate) {
            minRefreshRate = Math.min(minRefreshRate, refreshRate);
            maxRefreshRate = Math.max(maxRefreshRate, refreshRate);
        }
    }

    public synchronized Summary summarize() {
        if (frames.isEmpty()) throw new IllegalStateException("No valid frame reports");
        String source = overruns.isEmpty() ? "unavailable" : deadlineFrames == overruns.size()
            ? "deadline" : deadlineFrames == 0 ? "refresh_rate" : "mixed";
        String status = rejectedDeadlines > 0 ? "suspect_deadline" : unavailableDeadlines > 0
            ? "missing_deadline" : droppedReports > 0 || invalidReports > 0 ? "incomplete_reports" : "usable";
        boolean usable = status.equals("usable");
        return new Summary(frames.size(), usable ? misses : -1, droppedReports, invalidReports, source,
            percentile(frames, .50), percentile(frames, .90), percentile(frames, .95),
            percentile(layouts, .95), usable ? percentile(overruns, .95) : Double.NaN,
            Double.isFinite(minRefreshRate) ? minRefreshRate : 0d, maxRefreshRate,
            status, overruns.size(), rejectedDeadlines, unavailableDeadlines,
            rawDeadlines.isEmpty() ? Double.NaN : Collections.min(rawDeadlines),
            percentile(rawDeadlines, .50), percentile(rawDeadlines, .95),
            rawDeadlines.isEmpty() ? Double.NaN : Collections.max(rawDeadlines));
    }

    private static double percentile(List<Double> values, double p) {
        if (values.isEmpty()) return Double.NaN;
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get((int) ((sorted.size() - 1) * p));
    }

    public static final class Summary {
        public final int frames, deadlineMisses, droppedReports, invalidReports;
        public final String budgetSource;
        public final String budgetStatus;
        public final int budgetFrames, rejectedDeadlines, unavailableDeadlines;
        public final double rawDeadlineMin, rawDeadlineP50, rawDeadlineP95, rawDeadlineMax;
        public final double p50, p90, p95, layoutP95, overrunP95, refreshRateMin, refreshRateMax;

        Summary(int frames, int misses, int dropped, int invalid, String source,
                double p50, double p90, double p95, double layout, double overrun, double minRate, double maxRate,
                String status, int budgetFrames, int rejected, int unavailable,
                double rawMin, double rawP50, double rawP95, double rawMax) {
            this.frames = frames; deadlineMisses = misses; droppedReports = dropped; invalidReports = invalid;
            budgetSource = source; this.p50 = p50; this.p90 = p90; this.p95 = p95;
            layoutP95 = layout; overrunP95 = overrun; refreshRateMin = minRate; refreshRateMax = maxRate;
            budgetStatus = status; this.budgetFrames = budgetFrames;
            rejectedDeadlines = rejected; unavailableDeadlines = unavailable;
            rawDeadlineMin = rawMin; rawDeadlineP50 = rawP50; rawDeadlineP95 = rawP95; rawDeadlineMax = rawMax;
        }

        public String format() {
            return String.format(Locale.US,
                "frames=%d p50=%.3f p90=%.3f p95=%.3f layoutP95=%.3f overrunP95=%s " +
                "deadlineMisses=%s budgetSource=%s budgetStatus=%s budgetFrames=%d " +
                "rejectedDeadlines=%d unavailableDeadlines=%d sanityMaxDeadlineMs=100 budgetValidation=heuristic_only " +
                "rawDeadlineMin=%s rawDeadlineP50=%s rawDeadlineP95=%s rawDeadlineMax=%s " +
                "refreshRateMin=%.2f refreshRateMax=%.2f droppedReports=%d invalidReports=%d",
                frames, p50, p90, p95, layoutP95, decimal(overrunP95),
                deadlineMisses < 0 ? "unavailable" : Integer.toString(deadlineMisses),
                budgetSource, budgetStatus, budgetFrames, rejectedDeadlines, unavailableDeadlines,
                decimal(rawDeadlineMin), decimal(rawDeadlineP50), decimal(rawDeadlineP95), decimal(rawDeadlineMax),
                refreshRateMin, refreshRateMax, droppedReports, invalidReports);
        }

        private static String decimal(double value) {
            return Double.isFinite(value) ? String.format(Locale.US, "%.3f", value) : "unavailable";
        }
    }
}
