package io.github.yeiner00.rolendario;

import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.os.Trace;
import android.view.FrameMetrics;
import android.view.MotionEvent;
import android.view.Window;
import android.view.WindowManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inspector.WindowInspector;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Benchmark de la propia ventana; verifica cada gesto antes de publicar métricas. */
public class CalendarGestureInstrumentation extends Instrumentation {
    // Platform-only APIs: a test APK copy of desugared java.time can shadow the
    // separately shrunk copy in the app, causing NoSuchMethodError at startup.
    private static final SimpleDateFormat MONTH_LABEL = new SimpleDateFormat(
        "'Calendario de' MMMM 'de' yyyy", new Locale("es", "CR"));

    private boolean draftOnly;

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        draftOnly = arguments != null && "true".equals(arguments.getString("draft_only"));
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            UiAutomation automation = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
            AccessibilityServiceInfo serviceInfo = automation.getServiceInfo();
            serviceInfo.flags |= AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
            automation.setServiceInfo(serviceInfo);
            if (draftOnly) {
                verifyNoteDraftRecreation();
                result.putString("stream", "Verified draft recreation completed; no note saved");
                finish(Activity.RESULT_OK, result);
                return;
            }
            // First case in the fresh instrumentation process: do not warm the
            // destination months before measuring their first visit.
            measure("horizontal_new_months");
            measure("horizontal_repeated");
            measure("vertical");
            verifySettingsReturn();
            result.putString("stream", "Verified gestures completed");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private void verifyNoteDraftRecreation() throws InterruptedException {
        if (Build.VERSION.SDK_INT < 29) throw new AssertionError("Draft window inspection requires API 29");
        final Activity[] current = new Activity[1];
        Application app = (Application) getTargetContext().getApplicationContext();
        Application.ActivityLifecycleCallbacks callbacks = new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity activity) {
                if (activity.getClass().getName().equals("io.github.yeiner00.rolendario.MainActivity")) current[0] = activity;
            }
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        };
        runOnMainSync(() -> app.registerActivityLifecycleCallbacks(callbacks));
        try {
            Activity original = startActivitySync(new Intent()
                .setClassName(getTargetContext().getPackageName(), "io.github.yeiner00.rolendario.MainActivity")
                .putExtra("note_date", "2026-09-15")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            runOnMainSync(() -> original.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
            waitForScene(scene -> scene.month != null && !scene.panel.isEmpty(), "notification calendar ready");
            // Opening the editor must happen after the notification effect settles.
            Thread.sleep(500);
            clickPopupOption("add_day_note");
            waitForEditableText(null);
            focusEditableField();
            String marker = "Borrador temporal de verificacion 066";
            boolean[] entered = { false };
            runOnMainSync(() -> {
                // Compose dialogs own a separate window. Commit through their
                // focused editor's public input connection, like an IME; never
                // inject global events or alter the device security settings.
                for (View root : WindowInspector.getGlobalWindowViews()) {
                    if (root.isAttachedToWindow() && getTargetContext().getPackageName().equals(root.getContext().getPackageName())) {
                        InputConnection connection = editorConnection(root);
                        if (connection != null && connection.commitText(marker, 1)) { entered[0] = true; break; }
                    }
                }
            });
            if (!entered[0]) throw new AssertionError("Own dialog has no active input connection");
            waitForEditableText(marker);
            runOnMainSync(original::recreate);
            long deadline = SystemClock.uptimeMillis() + 5000;
            boolean[] recreated = { false };
            do {
                runOnMainSync(() -> recreated[0] = current[0] != null && current[0] != original);
                if (recreated[0]) break;
                Thread.sleep(100);
            } while (SystemClock.uptimeMillis() < deadline);
            if (!recreated[0]) throw new AssertionError("Activity was not recreated");
            waitForEditableText(marker);
            Bundle status = new Bundle();
            status.putString("draft_smoke", "notificationIntent=true activityRecreated=true draftSurvived=true noteSaved=false");
            sendStatus(0, status);
        } finally {
            runOnMainSync(() -> {
                app.unregisterActivityLifecycleCallbacks(callbacks);
                if (current[0] != null) current[0].finish();
            });
        }
    }

    private InputConnection editorConnection(View view) {
        if (view.hasFocus() && view.onCheckIsTextEditor()) {
            InputConnection connection = view.onCreateInputConnection(new EditorInfo());
            if (connection != null) return connection;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                InputConnection connection = editorConnection(group.getChildAt(i));
                if (connection != null) return connection;
            }
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    private void focusEditableField() {
        AccessibilityNodeInfo root = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).getRootInActiveWindow();
        if (root == null) throw new AssertionError("Missing draft dialog");
        try {
            if (!getTargetContext().getPackageName().contentEquals(root.getPackageName() == null ? "" : root.getPackageName()) ||
                !editableNode(root, null, true)) throw new AssertionError("Cannot focus own draft editor");
        } finally { root.recycle(); }
    }

    @SuppressWarnings("deprecation")
    private boolean editableNode(AccessibilityNodeInfo node, String expected, boolean focus) {
        if (node.isVisibleToUser() && node.isEditable() &&
            (expected == null || expected.contentEquals(node.getText() == null ? "" : node.getText()))) {
            return !focus || node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try { if (editableNode(child, expected, focus)) return true; }
                finally { child.recycle(); }
            }
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    private void waitForEditableText(String expected) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 5000;
        do {
            waitForIdleSync();
            AccessibilityNodeInfo root = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).getRootInActiveWindow();
            if (root != null) {
                try {
                    if (getTargetContext().getPackageName().contentEquals(root.getPackageName() == null ? "" : root.getPackageName()) &&
                        editableNode(root, expected, false)) return;
                } finally { root.recycle(); }
            }
            Thread.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError(expected == null ? "Draft editor not found" : "Draft content missing");
    }

    private void verifySettingsReturn() throws InterruptedException {
        Activity activity = startActivitySync(new Intent()
            .setClassName(getTargetContext().getPackageName(), "io.github.yeiner00.rolendario.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        runOnMainSync(() -> activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        try {
            Scene initial = waitForScene(scene -> scene.month != null && !scene.options.isEmpty(), "options entry");
            swipeMonth(activity, initial, true);
            Integer expected = initial.month + 1;
            waitForScene(scene -> expected.equals(scene.month), "month before settings");
            for (int i = 0; i < 3; i++) {
                Scene calendar = waitForScene(scene -> !scene.options.isEmpty(), "options button");
                tap(activity, calendar.options);
                waitForScene(scene -> !scene.settings.isEmpty(), "settings menu option");
                clickPopupOption("settings_button");
                waitForScene(scene -> !scene.back.isEmpty(), "settings cancel button");
                clickPopupOption("cancel_settings_button");
                waitForScene(scene -> expected.equals(scene.month), "settings must preserve month");
                long deadline = SystemClock.uptimeMillis() + 1500;
                do {
                    Scene stable = readScene();
                    if (stable == null || !expected.equals(stable.month)) {
                        throw new AssertionError("Month changed after settings return: " + stable);
                    }
                    Thread.sleep(100);
                } while (SystemClock.uptimeMillis() < deadline);
            }
            Scene current = waitForScene(scene -> expected.equals(scene.month), "calendar after settings");
            swipeMonth(activity, current, false);
            waitForScene(scene -> initial.month.equals(scene.month), "gesture must still work after settings");
            Bundle result = new Bundle();
            result.putString("settings_smoke", "verifiedReturns=3 monthStable=true subsequentSwipe=true");
            sendStatus(0, result);
        } finally { runOnMainSync(activity::finish); }
    }

    private void tap(Activity activity, Rect bounds) throws InterruptedException {
        int[] origin = new int[2];
        runOnMainSync(() -> activity.getWindow().getDecorView().getLocationOnScreen(origin));
        long start = SystemClock.uptimeMillis();
        float x = bounds.exactCenterX() - origin[0], y = bounds.exactCenterY() - origin[1];
        event(activity, start, MotionEvent.ACTION_DOWN, x, y);
        Thread.sleep(50);
        event(activity, start, MotionEvent.ACTION_UP, x, y);
        Thread.sleep(450);
    }

    @SuppressWarnings("deprecation")
    private void clickPopupOption(String tag) {
        // The dropdown has its own window, so activity.dispatchTouchEvent cannot
        // reach it. Use its real accessibility action outside measured windows.
        AccessibilityNodeInfo root = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).getRootInActiveWindow();
        if (root == null) throw new AssertionError("Missing popup window: " + tag);
        try {
            if (!getTargetContext().getPackageName().contentEquals(root.getPackageName() == null ? "" : root.getPackageName()) ||
                !clickTagged(root, tag)) throw new AssertionError("Cannot click popup option: " + tag);
        } finally { root.recycle(); }
    }

    @SuppressWarnings("deprecation")
    private boolean clickTagged(AccessibilityNodeInfo node, String tag) {
        if (node.isVisibleToUser() && matches(node.getViewIdResourceName(), tag)) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                try { if (clickTagged(child, tag)) return true; }
                finally { child.recycle(); }
            }
        }
        return false;
    }

    private void measure(String name) throws InterruptedException {
        Activity activity = startActivitySync(new Intent()
            .setClassName(getTargetContext().getPackageName(), "io.github.yeiner00.rolendario.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        runOnMainSync(() -> activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        GestureFrameStats stats = new GestureFrameStats(Build.VERSION.SDK_INT >= 31);
        List<String> rawSamples = new ArrayList<>();
        int[] sampled = new int[2];
        HandlerThread thread = new HandlerThread("calendar-frame-metrics");
        thread.start();
        Handler handler = new Handler(thread.getLooper());
        Window.OnFrameMetricsAvailableListener listener = (window, metrics, dropped) -> {
            long total = metrics.getMetric(FrameMetrics.TOTAL_DURATION);
            long deadline = Build.VERSION.SDK_INT >= 31 ? metrics.getMetric(FrameMetrics.DEADLINE) : -1;
            stats.record(total, metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION), deadline, refreshRate(activity), dropped);
            boolean suspect = deadline >= GestureFrameStats.MAX_PLAUSIBLE_DEADLINE_NANOS;
            if (sampled[0] < 3 || suspect && sampled[1] < 3) {
                rawSamples.add("totalNanos=" + total + ",deadlineNanos=" + deadline +
                    ",intendedVsyncNanos=" + metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) +
                    ",vsyncNanos=" + metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP));
                sampled[0]++;
                if (suspect) sampled[1]++;
            }
        };
        boolean listening = false;
        boolean tracing = false;
        String traceName = "calendar_bench_" + name;
        try {
            Scene initial = waitForScene(scene -> scene.month != null && !scene.pager.isEmpty(), "calendar ready");
            boolean firstVisit = name.equals("horizontal_new_months");
            if (!firstVisit) journey(activity, name, new ArrayList<>());
            runOnMainSync(() -> activity.getWindow().addOnFrameMetricsAvailableListener(listener, handler));
            listening = true;
            if (Build.VERSION.SDK_INT >= 29) { Trace.beginAsyncSection(traceName, 1); tracing = true; }
            long windowStart = SystemClock.elapsedRealtimeNanos();
            List<Integer> visited = new ArrayList<>();
            int verified = journey(activity, name, visited);
            long windowEnd = SystemClock.elapsedRealtimeNanos();
            if (tracing) { Trace.endAsyncSection(traceName, 1); tracing = false; }
            runOnMainSync(() -> activity.getWindow().removeOnFrameMetricsAvailableListener(listener));
            listening = false;
            CountDownLatch drained = new CountDownLatch(1);
            handler.post(drained::countDown);
            if (!drained.await(2, TimeUnit.SECONDS)) throw new AssertionError("Frame callback queue did not drain");
            Bundle result = new Bundle();
            result.putString("gesture_metrics", "gesture=" + name + " verifiedGestures=" + verified +
                " warmup=" + !firstVisit + " firstVisitedMonths=" + visited.size() +
                " visitedMonthIndices=" + visited + " windowStartNanos=" + windowStart +
                " windowEndNanos=" + windowEnd + " " + stats.summarize().format());
            sendStatus(0, result);
            Bundle diagnostics = new Bundle();
            diagnostics.putString("frame_diagnostics", "gesture=" + name + " samples=" + rawSamples);
            sendStatus(0, diagnostics);
            if (firstVisit) {
                // Restore outside the measured/traced window; never mix return
                // trips over visited months into first-visit statistics.
                for (int i = 0; i < visited.size(); i++) {
                    Scene before = waitForScene(scene -> scene.month != null, "month before restoration");
                    swipeMonth(activity, before, false);
                    waitForScene(scene -> Integer.valueOf(before.month - 1).equals(scene.month), "restore previous month");
                }
                waitForScene(scene -> initial.month.equals(scene.month), "restore initial month after first visits");
            }
        } finally {
            if (tracing) Trace.endAsyncSection(traceName, 1);
            if (listening) runOnMainSync(() -> activity.getWindow().removeOnFrameMetricsAvailableListener(listener));
            runOnMainSync(activity::finish);
            thread.quitSafely();
        }
    }

    private int journey(Activity activity, String name, List<Integer> visited) throws InterruptedException {
        int verified = 0;
        if (name.equals("horizontal_new_months")) {
            Scene initial = waitForScene(scene -> scene.month != null, "initial month before first visits");
            for (int i = 1; i <= 6; i++) {
                Scene before = waitForScene(scene -> scene.month != null, "month before first visit");
                Integer expected = initial.month + i;
                swipeMonth(activity, before, true);
                Scene after = waitForScene(scene -> expected.equals(scene.month), "first visit must advance to " + expected);
                if (visited.contains(after.month)) throw new AssertionError("Repeated first-visit month: " + after.month);
                visited.add(after.month);
                verified++;
            }
        } else if (name.equals("horizontal_repeated")) {
            for (int i = 0; i < 6; i++) {
                Scene before = waitForScene(scene -> scene.month != null, "month before swipe");
                swipeMonth(activity, before, true);
                Integer next = before.month + 1;
                Scene after = waitForScene(scene -> next.equals(scene.month), "swipe left must advance one month");
                verified++;
                swipeMonth(activity, after, false);
                waitForScene(scene -> before.month.equals(scene.month), "swipe right must return one month");
                verified++;
            }
        } else {
            Scene initial = waitForScene(scene -> !scene.panel.isEmpty(), "mobile day panel");
            float hiddenHeight = 48f * activity.getResources().getDisplayMetrics().density;
            if (initial.panel.height() > hiddenHeight + 2f) {
                collapse(activity, initial);
                waitForScene(scene -> !scene.panel.isEmpty() && scene.panel.height() <= hiddenHeight + 2f, "panel must hide");
            }
            for (int i = 0; i < 6; i++) {
                Scene before = waitForScene(scene -> !scene.panel.isEmpty(), "hidden panel before opening");
                float x = before.panel.exactCenterX();
                swipe(activity, x, before.panel.exactCenterY(), x, before.pager.top + 2f);
                Scene after = waitForScene(scene -> !scene.panel.isEmpty() &&
                    scene.panel.height() > before.panel.height() + 8f && scene.visibleDays == 7,
                    "swipe up must expand the panel and leave exactly one week");
                verified++;
                collapse(activity, after);
                waitForScene(scene -> !scene.panel.isEmpty() && scene.panel.height() <= hiddenHeight + 2f &&
                    scene.visibleDays == 42, "swipe down must hide panel and restore six weeks");
                verified++;
            }
        }
        return verified;
    }

    private void swipeMonth(Activity activity, Scene scene, boolean left) throws InterruptedException {
        Rect bounds = scene.pager;
        swipe(activity, bounds.left + bounds.width() * (left ? .82f : .18f), bounds.exactCenterY(),
            bounds.left + bounds.width() * (left ? .18f : .82f), bounds.exactCenterY());
    }

    private void collapse(Activity activity, Scene scene) throws InterruptedException {
        float density = activity.getResources().getDisplayMetrics().density;
        float start = scene.panel.top + Math.min(24f * density, scene.panel.height() * .2f);
        swipe(activity, scene.panel.exactCenterX(), start, scene.panel.exactCenterX(), scene.panel.bottom - 2f);
    }

    private interface SceneCondition { boolean test(Scene scene); }

    private Scene waitForScene(SceneCondition condition, String expectation) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 5000;
        Scene last = null;
        do {
            waitForIdleSync();
            last = readScene();
            if (last != null && condition.test(last)) return last;
            Thread.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Gesture verification failed: " + expectation + "; last=" + last);
    }

    @SuppressWarnings("deprecation")
    private Scene readScene() {
        AccessibilityNodeInfo root = getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).getRootInActiveWindow();
        if (root == null) return null;
        try {
            if (!getTargetContext().getPackageName().contentEquals(root.getPackageName() == null ? "" : root.getPackageName())) return null;
            Scene scene = new Scene();
            collect(root, scene);
            return scene;
        } finally { root.recycle(); }
    }

    @SuppressWarnings("deprecation")
    private void collect(AccessibilityNodeInfo node, Scene scene) {
        if (node.isVisibleToUser()) {
            CharSequence dayDescription = node.getContentDescription();
            if (dayDescription != null && dayDescription.toString().startsWith("Día ")) scene.visibleDays++;
            String id = node.getViewIdResourceName();
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            if (matches(id, "settings_button")) scene.settings.set(bounds);
            if (matches(id, "more_options_button")) scene.options.set(bounds);
            if (matches(id, "cancel_settings_button")) scene.back.set(bounds);
            if (matches(id, "month_pager")) scene.pager.set(bounds);
            if (matches(id, "day_panel")) { scene.panel.set(bounds); scene.hasPanelContainer = true; }
            else if (!scene.hasPanelContainer && (matches(id, "day_panel_handle") || matches(id, "day_detail_panel"))) scene.panel.set(bounds);
            if (matches(id, "calendar_grid") && bounds.width() * bounds.height() > scene.gridArea) {
                CharSequence label = node.getContentDescription();
                if (label != null) {
                    try {
                        ParsePosition position = new ParsePosition(0);
                        MONTH_LABEL.setLenient(false);
                        Date date = MONTH_LABEL.parse(label.toString(), position);
                        if (date != null && position.getIndex() == label.length()) {
                            Calendar month = Calendar.getInstance();
                            month.setTime(date);
                            scene.month = month.get(Calendar.YEAR) * 12 + month.get(Calendar.MONTH);
                            scene.gridArea = bounds.width() * bounds.height();
                        }
                    } catch (RuntimeException invalidLabel) { /* Identidad ambigua: el recorrido no se acepta. */ }
                }
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) { try { collect(child, scene); } finally { child.recycle(); } }
        }
    }

    private static boolean matches(String actual, String tag) {
        return tag.equals(actual) || actual != null && actual.endsWith("/" + tag);
    }

    @SuppressWarnings("deprecation")
    private static float refreshRate(Activity activity) { return activity.getWindowManager().getDefaultDisplay().getRefreshRate(); }

    private void swipe(Activity activity, float x1, float y1, float x2, float y2) throws InterruptedException {
        int[] origin = new int[2];
        runOnMainSync(() -> activity.getWindow().getDecorView().getLocationOnScreen(origin));
        float rate = refreshRate(activity);
        long interval = Float.isFinite(rate) && rate > 0 ? Math.max(4, Math.round(1000f / rate)) : 16;
        int steps = Math.max(30, (int) (480 / interval));
        long start = SystemClock.uptimeMillis();
        event(activity, start, MotionEvent.ACTION_DOWN, x1 - origin[0], y1 - origin[1]);
        for (int step = 1; step <= steps; step++) {
            long remaining = start + step * interval - SystemClock.uptimeMillis();
            if (remaining > 0) Thread.sleep(remaining);
            float fraction = step / (float) steps;
            event(activity, start, MotionEvent.ACTION_MOVE,
                x1 + (x2 - x1) * fraction - origin[0], y1 + (y2 - y1) * fraction - origin[1]);
        }
        event(activity, start, MotionEvent.ACTION_UP, x2 - origin[0], y2 - origin[1]);
        Thread.sleep(450);
    }

    private void event(Activity activity, long start, int action, float x, float y) {
        runOnMainSync(() -> {
            MotionEvent event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0);
            try { activity.dispatchTouchEvent(event); } finally { event.recycle(); }
        });
    }

    private static final class Scene {
        final Rect pager = new Rect(), panel = new Rect(), settings = new Rect(), options = new Rect(), back = new Rect();
        Integer month;
        int gridArea, visibleDays;
        boolean hasPanelContainer;
        @Override public String toString() { return "month=" + month + " pager=" + pager + " panel=" + panel + " visibleDays=" + visibleDays; }
    }
}
