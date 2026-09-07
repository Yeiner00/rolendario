# Fluid Month Pager Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace month-swap animation with an infinite HorizontalPager that follows the finger 1:1.

**Architecture:** New pure helper file `MonthPager.kt` maps pager pages to `YearMonth`; `MainScreen.kt` hosts one `HorizontalPager` (phone + tablet), settling syncs `ViewModel.selectMonth`, external month picks animate the pager.

**Tech Stack:** Jetpack Compose Foundation Pager (`androidx.compose.foundation.pager`), existing `MainViewModel`, Robolectric + compose-ui-test.

---

## File structure

- Add: `gradle/libs.versions.toml` — one library entry `androidx-compose-foundation`.
- Modify: `app/build.gradle.kts` — one `implementation(...)` line.
- Create: `app/src/main/java/com/example/ui/calendar/MonthPager.kt` — `CENTER_PAGE`, `monthForPage(anchor, page)`, `pagesBetween(from, to)`. Pure, no Compose.
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt` — pager state, phone pager, tablet pager, remove horizontal drag detector, sync effects, dialog/today animate.
- Create: `app/src/test/java/com/example/ui/calendar/MonthPagerTest.kt` — plain JUnit unit tests.
- Modify: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt` — add swipe regression test.

---

### Task 1: Foundation Pager dependency

**Files:**
- Modify: `gradle/libs.versions.toml:55`
- Modify: `app/build.gradle.kts:75`

- [ ] **Step 1: Add catalog entry**

```toml
androidx-compose-foundation = { group = "androidx.compose.foundation", name = "foundation" }
```

Insert after line 55 (`androidx-compose-ui-graphics`) in `gradle/libs.versions.toml`.

- [ ] **Step 2: Add implementation line**

```kotlin
implementation(libs.androidx.compose.foundation)
```

Insert after `implementation(libs.androidx.compose.ui.graphics)` in `app/build.gradle.kts` dependencies.

- [ ] **Step 3: Sync and verify import resolves**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:compileDebugKotlin 2>&1 | Select-Object -Last 5
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add gradle/libs.versions.toml app/build.gradle.kts
git commit -m "chore: add compose foundation pager dependency"
```

---

### Task 2: MonthPager pure helpers with TDD

**Files:**
- Create: `app/src/main/java/com/example/ui/calendar/MonthPager.kt`
- Test: `app/src/test/java/com/example/ui/calendar/MonthPagerTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.example.ui.calendar

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class MonthPagerTest {
    @Test
    fun `center page maps to anchor`() {
        val anchor = YearMonth.of(2026, 9)
        assertEquals(anchor, monthForPage(anchor, CENTER_PAGE))
    }

    @Test
    fun `plus one page is next month`() {
        val anchor = YearMonth.of(2026, 9)
        assertEquals(YearMonth.of(2026, 10), monthForPage(anchor, CENTER_PAGE + 1))
    }

    @Test
    fun `minus twelve pages is previous year`() {
        val anchor = YearMonth.of(2026, 9)
        assertEquals(YearMonth.of(2025, 9), monthForPage(anchor, CENTER_PAGE - 12))
    }

    @Test
    fun `pages between counts month delta`() {
        assertEquals(1, pagesBetween(YearMonth.of(2026, 9), YearMonth.of(2026, 10)))
        assertEquals(-2, pagesBetween(YearMonth.of(2026, 9), YearMonth.of(2026, 7)))
        assertEquals(0, pagesBetween(YearMonth.of(2026, 9), YearMonth.of(2026, 9)))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.calendar.MonthPagerTest" 2>&1 | Select-Object -Last 8
```

Expected: FAIL, compilation error `unresolved reference monthForPage`.

- [ ] **Step 3: Write minimal implementation**

```kotlin
package com.example.ui.calendar

import java.time.YearMonth

const val CENTER_PAGE: Int = Int.MAX_VALUE / 2

fun monthForPage(anchorMonth: YearMonth, page: Int): YearMonth =
    anchorMonth.plusMonths((page - CENTER_PAGE).toLong())

fun pagesBetween(from: YearMonth, to: YearMonth): Int =
    (to.year - from.year) * 12 + (to.monthValue - from.monthValue)
```

- [ ] **Step 4: Run test to verify it passes**

Run same command as Step 2.
Expected: `BUILD SUCCESSFUL`, 4 tests pass.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/calendar/MonthPager.kt app/src/test/java/com/example/ui/calendar/MonthPagerTest.kt
git commit -m "feat: add infinite month pager helpers"
```

---

### Task 3: Phone branch pager (finger follows month)

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:1-50` (imports)
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:184-335` (phone column)

- [ ] **Step 1: Add imports**

```kotlin
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.example.ui.calendar.CENTER_PAGE
import com.example.ui.calendar.monthForPage
import com.example.ui.calendar.pagesBetween
```

- [ ] **Step 2: Create pager state in MainScreen (after `isDayPanelVisible` declaration)**

```kotlin
val anchorMonth = remember { currentMonth }
val pagerState = rememberPagerState(
    initialPage = CENTER_PAGE + pagesBetween(anchorMonth, currentMonth),
    pageCount = { Int.MAX_VALUE }
)
LaunchedEffect(pagerState.settledPage) {
    val settledMonth = monthForPage(anchorMonth, pagerState.settledPage)
    if (settledMonth != currentMonth) viewModel.selectMonth(settledMonth)
}
```

- [ ] **Step 3: Replace phone `Box(weight 1f)` + `AnimatedContent` with pager**

Replace the block starting `Box(modifier = Modifier.weight(1f).fillMaxWidth())`
containing `AnimatedContent(targetState = currentMonth ...)` with:

```kotlin
HorizontalPager(
    state = pagerState,
    beyondViewportPageCount = 1,
    modifier = Modifier.weight(1f).fillMaxWidth().testTag("month_pager")
) { page ->
    val month = monthForPage(anchorMonth, page)
    CalendarDaysGrid(
        currentMonth = month,
        selectedDate = selectedDate,
        config = config,
        dateIndex = calendarDateIndex,
        isExpanded = true,
        showHolidayLabels = !isDayPanelVisible,
        onDayClick = { date -> viewModel.selectDate(date) },
        onPrevMonth = { viewModel.prevMonth() },
        onNextMonth = { viewModel.nextMonth() },
        modifier = Modifier.fillMaxSize()
    )
}
```

Keep `CalendarColorLegend`, detail panel, handle unchanged.

- [ ] **Step 4: Remove horizontal drag detector from `CalendarDaysGrid`**

In `CalendarDaysGrid`, delete the `.pointerInput(currentMonth) { detectHorizontalDragGestures(...) }`
chain and the `totalDragAmount` state. Keep the root `Column` with
`testTag("calendar_grid")` + padding. Remove now-unused imports
`detectHorizontalDragGestures` and `mutableFloatStateOf` for that var only.

- [ ] **Step 5: Run existing tests**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest" 2>&1 | Select-Object -Last 8
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "feat: fluid infinite month pager on phone"
```

---

### Task 4: Tablet branch pager

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:191-261` (wide Row branch)

- [ ] **Step 1: Replace tablet `Box(weight 1.2f)` + `AnimatedContent` with same pager**

```kotlin
HorizontalPager(
    state = pagerState,
    beyondViewportPageCount = 1,
    modifier = Modifier.weight(1.2f).fillMaxHeight().testTag("month_pager")
) { page ->
    val month = monthForPage(anchorMonth, page)
    CalendarDaysGrid(
        currentMonth = month,
        selectedDate = selectedDate,
        config = config,
        dateIndex = calendarDateIndex,
        isExpanded = true,
        showHolidayLabels = !isDayPanelVisible,
        onDayClick = { date -> viewModel.selectDate(date) },
        onPrevMonth = { viewModel.prevMonth() },
        onNextMonth = { viewModel.nextMonth() },
        modifier = Modifier.fillMaxSize()
    )
}
```

Shares the same `pagerState` from Task 3. Right column (legend + detail) unchanged.

- [ ] **Step 2: Compile**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:compileDebugKotlin 2>&1 | Select-Object -Last 5
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "feat: fluid infinite month pager on tablet"
```

---

### Task 5: External month changes animate the pager

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt` (dialog, today button)

- [ ] **Step 1: Add sync effect (next to the settledPage effect)**

```kotlin
LaunchedEffect(currentMonth) {
    val expected = monthForPage(anchorMonth, pagerState.settledPage)
    if (currentMonth != expected) {
        val target = pagerState.settledPage + pagesBetween(expected, currentMonth)
        pagerState.animateScrollToPage(target)
    }
}
```

Guard prevents loops: pager-driven changes already match, only external picks animate.

- [ ] **Step 2: Verify dialog + today paths need no other change**

`MonthYearSelectorDialog` calls `viewModel.selectMonth(selected)` and the today
button calls `viewModel.goToToday()` — both flow through `currentMonth`, caught by
the effect above. No direct pager calls needed.

- [ ] **Step 3: Run full unit suite**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest 2>&1 | Select-Object -Last 8
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "feat: sync month picker and today button with pager"
```

---

### Task 6: Swipe regression test + install on device

**Files:**
- Modify: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt`

- [ ] **Step 1: Write the failing swipe test**

```kotlin
@Test
fun `swipe left advances one month`() {
    val application = androidx.test.core.app.ApplicationProvider
        .getApplicationContext<android.app.Application>()
    application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE)
        .edit().clear().commit()
    val viewModel = com.example.ui.viewmodel.MainViewModel(application)
    val start = viewModel.currentMonth.value

    composeTestRule.setContent {
        com.example.ui.theme.MyApplicationTheme {
            MainScreen(viewModel = viewModel, onNavigateToSettings = {}, onNavigateToCalculator = {})
        }
    }
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
        try {
            composeTestRule.onNodeWithTag("month_pager").fetchSemanticsNode(); true
        } catch (e: AssertionError) { false }
    }
    composeTestRule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
        viewModel.currentMonth.value == start.plusMonths(1)
    }
}
```

Required imports: `androidx.compose.ui.test.performTouchInput`, `androidx.compose.ui.test.swipeLeft`.

- [ ] **Step 2: Run to verify it fails before pager (or passes after)**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest" 2>&1 | Select-Object -Last 8
```

Expected after Tasks 3-5: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Install debug on connected device**

Run:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME="C:\Users\usuario\AppData\Local\Android\Sdk"; .\gradlew.bat :app:installDebug 2>&1 | Select-Object -Last 6
```

Expected: `Installed on 1 device. BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit + push**

```bash
git add app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt
git commit -m "test: month pager swipe regression"
git push origin main
```
