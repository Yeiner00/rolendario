# Day Detail Drag Panel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Day detail card follows the finger 1:1 with snap on 3 stops (Hidden 48dp / Normal 320dp / Expanded 70%).

**Architecture:** Pure helper file `DayPanelAnchors.kt` owns stop math + snap; phone branch of `MainScreen.kt` hosts an `anchoredDraggable` panel whose height drives the calendar (`weight(1f)`) live. Tablet untouched.

**Tech Stack:** Compose Foundation `anchoredDraggable` (BOM 2024.09.00), existing `MainViewModel`, Robolectric + compose-ui-test.

---

## File structure

- Create: `app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt` — `DayPanelAnchor` enum, `panelHeightForAnchor()`, `targetAnchor()`. Pure Kotlin, no Compose.
- Create: `app/src/test/java/com/example/ui/calendar/DayPanelAnchorsTest.kt` — plain JUnit.
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:300-329` — phone panel only.
- Modify: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt` — drag regression tests.

---

### Task 1: Anchor math + snap with TDD

**Files:**
- Create: `app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt`
- Test: `app/src/test/java/com/example/ui/calendar/DayPanelAnchorsTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.example.ui.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

class DayPanelAnchorsTest {
    @Test
    fun `heights map to stops`() {
        assertEquals(48f, panelHeightForAnchor(DayPanelAnchor.Hidden, availableHeightPx = 1000f), 0.01f)
        assertEquals(320f, panelHeightForAnchor(DayPanelAnchor.Normal, availableHeightPx = 1000f), 0.01f)
        assertEquals(700f, panelHeightForAnchor(DayPanelAnchor.Expanded, availableHeightPx = 1000f), 0.01f)
    }

    @Test
    fun `snap goes to nearest stop`() {
        val anchors = mapOf(
            DayPanelAnchor.Hidden to 48f,
            DayPanelAnchor.Normal to 320f,
            DayPanelAnchor.Expanded to 700f
        )
        assertEquals(DayPanelAnchor.Hidden, targetAnchor(currentOffsetPx = 100f, velocityPxPerSec = 0f, anchors = anchors))
        assertEquals(DayPanelAnchor.Normal, targetAnchor(currentOffsetPx = 300f, velocityPxPerSec = 0f, anchors = anchors))
        assertEquals(DayPanelAnchor.Expanded, targetAnchor(currentOffsetPx = 650f, velocityPxPerSec = 0f, anchors = anchors))
    }

    @Test
    fun `strong fling jumps one stop in fling direction`() {
        val anchors = mapOf(
            DayPanelAnchor.Hidden to 48f,
            DayPanelAnchor.Normal to 320f,
            DayPanelAnchor.Expanded to 700f
        )
        assertEquals(DayPanelAnchor.Expanded, targetAnchor(currentOffsetPx = 330f, velocityPxPerSec = -3000f, anchors = anchors))
        assertEquals(DayPanelAnchor.Hidden, targetAnchor(currentOffsetPx = 310f, velocityPxPerSec = 3000f, anchors = anchors))
    }
}
```

Convention: offset = panel height in px (bigger = more expanded). Up-fling = negative velocity.

- [ ] **Step 2: Run test to verify it fails**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.calendar.DayPanelAnchorsTest" 2>&1 | Select-Object -Last 8
```

Expected: FAIL, `unresolved reference panelHeightForAnchor`.

- [ ] **Step 3: Write minimal implementation**

```kotlin
package com.example.ui.calendar

import kotlin.math.abs

enum class DayPanelAnchor { Hidden, Normal, Expanded }

fun panelHeightForAnchor(
    anchor: DayPanelAnchor,
    availableHeightPx: Float,
    hiddenPx: Float = 48f,
    normalPx: Float = 320f,
    expandedFraction: Float = 0.7f
): Float = when (anchor) {
    DayPanelAnchor.Hidden -> hiddenPx
    DayPanelAnchor.Normal -> normalPx
    DayPanelAnchor.Expanded -> availableHeightPx * expandedFraction
}

fun targetAnchor(
    currentOffsetPx: Float,
    velocityPxPerSec: Float,
    anchors: Map<DayPanelAnchor, Float>,
    flingThresholdPxPerSec: Float = 1250f
): DayPanelAnchor {
    val ordered = anchors.entries.sortedBy { it.value }
    val nearest = ordered.minByOrNull { abs(it.value - currentOffsetPx) }!!.key
    if (abs(velocityPxPerSec) < flingThresholdPxPerSec) return nearest
    val idx = ordered.indexOfFirst { it.key == nearest }
    return if (velocityPxPerSec < 0) ordered[minOf(idx + 1, ordered.lastIndex)].key
    else ordered[maxOf(idx - 1, 0)].key
}
```

Note: test uses dp-numbers as px-numbers (density 1 in unit test) — intentional.

- [ ] **Step 4: Run test to verify it passes**

Run same command as Step 2.
Expected: `BUILD SUCCESSFUL`, 3 tests pass.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt app/src/test/java/com/example/ui/calendar/DayPanelAnchorsTest.kt
git commit -m "feat: day panel anchor math and snap"
```

---

### Task 2: Phone panel follows finger with 3 stops

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:1-50` (imports)
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:108-135` (panel state)
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:300-329` (phone panel block)

- [ ] **Step 1: Add imports**

```kotlin
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.ui.calendar.DayPanelAnchor
import com.example.ui.calendar.panelHeightForAnchor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
```

If `AnchoredDraggableState` constructor differs in the resolved foundation version, adapt to what compiles (API moved between 1.6/1.7): keep `initialValue = DayPanelAnchor.Normal`, anchors built with `DraggableAnchors { }`, positional/velocity thresholds default. Behavior contract (3 stops, snap) matters, not the exact overload.

- [ ] **Step 2: Replace panel visibility boolean with anchor state (phone branch scope)**

Keep `isDayPanelVisible` field for API compatibility but derive it: visible = anchor != Hidden. Add next to it:

```kotlin
val scope = rememberCoroutineScope()
```

The anchor state itself must be created inside a `BoxWithConstraints` (needs available height for the 70% stop). Wrap the phone `Column` content: calendar (`weight(1f)`), legend, then panel container whose height = `dragState.offset` px. Delete both `AnimatedVisibility` blocks for the panel/handle and the `CollapsedDayPanelHandle` usage in the phone branch (keep the composable for later deletion or tablet reuse).

- [ ] **Step 3: Wire drag gesture on panel header**

Apply to the panel root Card:

```kotlin
.anchoredDraggable(
    state = dragState,
    orientation = Orientation.Vertical,
    reverseDirection = true
)
```

`reverseDirection = true` so dragging up grows the height (offset = height). Header handle + date row stay as the visual grip. Tapping the collapsed 48dp bar animates to Normal:

```kotlin
scope.launch { dragState.animateTo(DayPanelAnchor.Normal) }
```

- [ ] **Step 4: Compile + run stability suite**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest" 2>&1 | Select-Object -Last 8
```

Expected: `BUILD SUCCESSFUL` (heights may now compose 1 pager × 1 panel; multi-node calendar assertions from pager task still hold).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "feat: draggable day panel with 3 snap stops"
```

---

### Task 3: Scroll interplay + FAB

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt` (DayDetailPanel call site + FAB)

- [ ] **Step 1: Inner scroll only in Expanded**

Pass `scrollEnabled: Boolean = (anchor == DayPanelAnchor.Expanded)` into `DayDetailPanel` (add param, default true to avoid breaking tablet). Inside, apply `verticalScroll` only when enabled:

```kotlin
val scrollMod = if (scrollEnabled) Modifier.verticalScroll(rememberScrollState()) else Modifier
Column(modifier = Modifier.fillMaxWidth().weight(1f).then(scrollMod)) { ... }
```

- [ ] **Step 2: FAB visibility**

```kotlin
floatingActionButton = {
    if (dragAnchor != DayPanelAnchor.Expanded) {
        FloatingActionButton(...) { ... }
    }
}
```

In phone branch the anchor state is in scope; hoist it above `Scaffold` if needed so both FAB and panel share it. Keep 64dp bottom padding behavior for Hidden.

- [ ] **Step 3: Run full suite**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest 2>&1 | Select-Object -Last 8
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "feat: panel scroll interplay and FAB visibility"
```

---

### Task 4: Drag regression tests + install

**Files:**
- Modify: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt`

- [ ] **Step 1: Add drag tests (keep existing tests unchanged)**

```kotlin
@Test
fun `drag panel up expands it`() {
    val application = androidx.test.core.app.ApplicationProvider
        .getApplicationContext<android.app.Application>()
    application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE)
        .edit().clear().commit()
    val viewModel = com.example.ui.viewmodel.MainViewModel(application)
    composeTestRule.setContent {
        com.example.ui.theme.MyApplicationTheme {
            MainScreen(viewModel = viewModel, onNavigateToSettings = {}, onNavigateToCalculator = {})
        }
    }
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
        try { composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode(); true }
        catch (e: AssertionError) { false }
    }
    val startH = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
    composeTestRule.onNodeWithTag("day_detail_panel").performTouchInput { swipeUp() }
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
        composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height > startH + 10f
    }
}

@Test
fun `tap day keeps panel height stable`() {
    val application = androidx.test.core.app.ApplicationProvider
        .getApplicationContext<android.app.Application>()
    application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE)
        .edit().clear().commit()
    val viewModel = com.example.ui.viewmodel.MainViewModel(application)
    composeTestRule.setContent {
        com.example.ui.theme.MyApplicationTheme {
            MainScreen(viewModel = viewModel, onNavigateToSettings = {}, onNavigateToCalculator = {})
        }
    }
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
        try { composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode(); true }
        catch (e: AssertionError) { false }
    }
    val h1 = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
    viewModel.selectDate(java.time.LocalDate.now().plusDays(3))
    composeTestRule.waitForIdle()
    val h2 = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
    org.junit.Assert.assertEquals(h1, h2, 1f)
}
```

Required imports: `androidx.compose.ui.test.performTouchInput`, `androidx.compose.ui.test.swipeUp`.

- [ ] **Step 2: Run stability suite**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest" 2>&1 | Select-Object -Last 8
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Install on device**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:installDebug 2>&1 | Select-Object -Last 6
```

Expected: `Installed on 1 device. BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit (no push)**

```bash
git add app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt
git commit -m "test: day panel drag regression"
```
