# Plan 027: Tests que hoy no pueden fallar cuando importan

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- app/src/test/java/com/example/ui/viewmodel/MainViewModelSaveTest.kt app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt app/src/test/java/com/example/utils`
> On mismatch with excerpts below, STOP.

## Status

- **Priority**: P1
- **Effort**: S-M
- **Risk**: LOW (test-only; one optional production race fix is gated)
- **Depends on**: none (parallel-safe with 026)
- **Category**: tests
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 2 — confianza de la suite

## Why this matters

Several tests advertise coverage they do not provide: prepopulate can “pass” without touching the DB, the concurrent-save test serializes both saves before asserting no clobber, the grid stability test only requires one composed grid, and wall-clock “perf” budgets are ~100× above realistic cost. False-green tests are worse than no tests — regressions in seeding, lost updates, pager over-composition, and real slowdowns ship green. This plan makes each test fail when the behavior it names breaks, without changing app runtime performance.

## Current state

**1. Prepopulate test never proves the DB row exists**

- `app/src/test/java/com/example/ui/viewmodel/MainViewModelSaveTest.kt:171-189` — `checkAndPrepopulate inserts default when empty` polls `viewModel.shiftConfig.value` for `8/8`.
- Prefs are cleared in `setUp` (`:57-61`); `MainViewModel` seeds the StateFlow from `ShiftConfig.DEFAULT` (8/8) at init (`MainViewModel.kt:39-51`) — so the poll can succeed with **zero DB interaction**.
- Trailing `assertTrue(true)` at `:188` asserts nothing.
- `awaitPrepopulate` (`:75-85`) swallows all exceptions and returns silently on 5s timeout.

**2. “concurrent saves don’t clobber” is sequential**

- `MainViewModelSaveTest.kt:136-169` — calls `saveShiftConfig` (`:141`), **polls until that save fully lands** (`:142-151`), then calls `saveLabels` (`:152`).
- Production is two fire-and-forget `viewModelScope.launch` read-modify-write blocks (`MainViewModel.kt:81-105`) both calling `repository.firstConfigOrDefault()` — a real race exists on paper; the test never interleaves them.

**3. Grid count assertion cannot fail for over-composition**

- `MainScreenCalendarStabilityTest.kt:99-102` — `assertTrue(grids.size >= 1)` with stale comment claiming `beyondViewportPageCount=1` composes 3 grids.
- Production uses `beyondViewportPageCount = 0` (`MainScreen.kt:263`, `:294`).
- Inner `waitUntil` (`:90-91`) only waits for `size < 1`.

**4. Wall-clock budgets cannot fire**

- `ShiftCalculatorPerfTest.kt:42-48` — 840 grid computations under **1000 ms**.
- `PayDayConfigPerfTest.kt` / `CRHolidayConfigPerfTest.kt` — 840 lookups under **2000 ms**.
- Typical cost is microseconds/op; only ~100× regressions would fail. Calendar path is already memoized per month (`CalendarGrid.kt:79-89`).

**Conventions**: JUnit4 + Robolectric `@Config(sdk = [36])`, `runBlocking` in save tests, Spanish backtick test names in some files, English in others — **match the file you edit**. Commits: `test:` / `fix:`.

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` | — |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |

## Scope

**In scope**:
- `app/src/test/java/com/example/ui/viewmodel/MainViewModelSaveTest.kt`
- `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt`
- `app/src/test/java/com/example/utils/ShiftCalculatorPerfTest.kt`
- `app/src/test/java/com/example/utils/PayDayConfigPerfTest.kt`
- `app/src/test/java/com/example/utils/CRHolidayConfigPerfTest.kt`
- `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` **only if** Step 4’s race test fails (see gated fix)

**Out of scope**:
- Gesture/instrumentation tests, Roborazzi, migration tests
- Changing `ShiftRepository` public API beyond what a test fake requires (prefer fake at VM constructor — `MainViewModel(application, repository, prefs)` already injectable)
- UI behavior, performance of production code unrelated to the race fix

## Git workflow

- Branch: `test/027-suite-honesta`
- Commits: one per logical unit, e.g. `test: prepopulate asserta la fila DAO`, `test: upper bound de grids compuestos`, `test: quita umbrales wall-clock inalcanzables`
- Do NOT push unless instructed.

## Steps

### Step 1: Prepopulate test asserts the DAO row

In `MainViewModelSaveTest`, rewrite `checkAndPrepopulate inserts default when empty`:

- After creating the VM, poll **`AppDatabase.getDatabase(app()).shiftConfigDao().getShiftConfigSuspended()`** until non-null (reuse deadline pattern), then assert the row’s `workDays/freeDays` are 8/8 **from the DAO**, not from `shiftConfig.value`.
- Delete `assertTrue(true)`.
- Change `awaitPrepopulate` to `org.junit.Assert.fail("prepopulate timeout")` when the deadline expires (do not swallow).

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.viewmodel.MainViewModelSaveTest"` → pass.

**Mutation check**: temporarily break (in memory / local only) by not calling `checkAndPrepopulate` in a scratch run → test must fail; revert. If you cannot demonstrate fail-ability without leaving edits, reason carefully that the DAO path is what is asserted.

### Step 2: Upper bound on composed grids

In `MainScreenCalendarStabilityTest.calendar grid has test tag…`:

- After idle/settled pager, assert `grids.size >= 1 && grids.size <= 2` (with `beyondViewportPageCount = 0`, settled state should be 1–2 pages; if CI shows stable 3 during swipe residual, adjust bound only with evidence from a failing run log — document the bound in the comment).
- Replace the stale `beyondViewportPageCount=1` comment with: `beyondViewportPageCount=0 en MainScreen; presupuesto de grids = 1–2 en reposo`.

**Verify**: full unit suite exit 0. If the upper bound flakes twice → loosen to `<= 3` and note it; do not delete the bound entirely.

### Step 3: Remove wall-clock budgets; keep functional asserts

For each of the three perf tests:

- **Keep** correctness assertions (sizes, known holidays, consistency).
- **Remove** only the `elapsedMs < 1000` / `< 2000` style asserts (and nanoTime wrappers if now unused).
- Optional: rename test display names from “fast” to neutral (`bulk grid status is consistent`) so names do not promise timing.

Do **not** tighten budgets (flake risk = bad for the suite). Real perf guards remain: `DayPanelGesturePerformanceTest` + device instrumentation (plan 025).

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` → exit 0.

### Step 4 (gated): Real concurrent-save test

Only after Steps 1–3 are green:

1. Add a test that starts `saveShiftConfig` and `saveLabels` **without waiting** between them (launch both, then wait for both field sets to appear).
2. Prefer driving interleaving via a test `ShiftRepository` subclass/fake that blocks inside `firstConfigOrDefault` until both reads have occurred (barrier), then releases — injected through `MainViewModel(app, repo, prefs)`.
3. **If the test fails** (lost update): apply the minimal production fix in `MainViewModel`:
   - Serialize saves with a `kotlinx.coroutines.sync.Mutex` around the read-modify-write in `saveShiftConfig` + `saveLabels` (or a single private `updateConfig` suspend that holds the mutex).
   - Do **not** change threading/dispatcher; do **not** add heavy locking on the UI frame path (saves are already off the frame in `viewModelScope.launch`).
4. **If the test passes** without a race (e.g. UnconfinedTestDispatcher serializes): keep the barrier test as documentation; do not add a Mutex “just in case” — no speculative production code.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` → exit 0 including the new test.

### Step 5: Full suite + compile

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` exit 0; `.\gradlew.bat :app:testDebugUnitTest` exit 0.

## Test plan

- New/fixed: prepopulate → DAO row; concurrent saves → interleaved or barrier; grid upper bound; no wall-clock-only tests.
- Pattern: existing `MainViewModelSaveTest` / `MainScreenCalendarStabilityTest`.
- Verification: full `:app:testDebugUnitTest` green.

## Done criteria

- [x] Prepopulate test fails if DAO never receives a row (assertion on DAO, no `assertTrue(true)`)
- [x] `awaitPrepopulate` fails loudly on timeout
- [x] Grid test asserts an upper bound; comment matches `beyondViewportPageCount = 0`
- [x] No `elapsedMs < 1000` / `2000` wall-clock budget remains in the three utils perf tests
- [x] Concurrent-save test does not serialize the two saves before the second starts
- [x] Production Mutex added — race confirmed by mutation (fail without Mutex)
- [x] `.\gradlew.bat :app:testDebugUnitTest` exits 0 (69)
- [x] `plans/README.md` row 027 → DONE

## STOP conditions

- Drift in in-scope test files vs excerpts.
- Grid upper bound cannot be stabilized after one bound adjustment → drop the upper bound, keep `>= 1`, report (do not ship flaky tests).
- Race test failure requires changing `ShiftRepository` signature or Room layer → STOP (too broad).
- Any temptation to “fix” production perf by changing calendar/gesture code → out of scope.

## Maintenance notes

- Reviewer: check Step 4 did not add unnecessary Mutex if race was already impossible under test.
- Future perf regressions are guarded by recomposition tests + device FPS (025), not unit wall-clock.
- If dispatcher model changes to `Dispatchers.Default` for saves, re-run the race test.
