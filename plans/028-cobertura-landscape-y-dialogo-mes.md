# Plan 028: Cobertura de layout ≥600.dp y del diálogo mes/año

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. On any STOP condition, stop and report. When done, update
> `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- app/src/main/java/com/example/ui/screens/MainScreen.kt app/src/main/java/com/example/ui/screens/MonthYearDialog.kt app/src/test/java/com/example/ui/screens`
> On mismatch, STOP.

## Status

- **Priority**: P2
- **Effort**: S-M
- **Risk**: LOW (additive tests only)
- **Depends on**: none (best after 027 so grid bounds are already honest)
- **Category**: tests
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 3 — cobertura ausente

## Why this matters

`maxWidth >= 600.dp` selects the entire tablet/landscape two-pane layout (pager + side legend/detail). Typical phone landscape widths cross that breakpoint, but zero tests instantiate it — the branch that ships to landscape phones is unguarded. The month/year picker dialog (header tap → navigate months) likewise has no tests. Both are pure test additions: zero production code change, zero runtime cost.

## Current state

- `app/src/main/java/com/example/ui/screens/MainScreen.kt:254` — `val isExpandedWidth = maxWidth >= 600.dp`
  - `:258-287` — wide branch: `Row`, pager `weight(1.2f)`, side `Column` with legend + `DayDetailPanel(enableSwipeToClose = false, onRequestClose = {})` (`:280-285`).
  - `:288+` — phone branch (Column).
  - `testTag("month_pager")` on both pagers (`:264`, `:295`).
- `app/src/main/java/com/example/ui/screens/MonthYearDialog.kt` (~172 lines) — opened from header; `MainScreen.kt` wires `header_month` / month selection (verify live `testTag`s with grep before writing selectors).
- Test tree: only qualifier usage is `GreetingScreenshotTest.kt:17` (`Pixel8` portrait). No `w600dp` / `MonthYear` tests (`grep` over `app/src/test` is empty for those keys).
- Pattern to copy: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt` — Robolectric, `createComposeRule`, clear `turnosync_prefs`, `MainViewModel`, `waitUntil` + testTags.

**Conventions**: `@RunWith(RobolectricTestRunner::class)`, `@Config(sdk = [36])`, backtick English/Spanish names as in neighbors. Commit: `test:`.

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | JAVA_HOME / ANDROID_HOME as in README | — |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |

## Scope

**In scope**:
- New test file(s) under `app/src/test/java/com/example/ui/screens/` (e.g. `MainScreenWideLayoutTest.kt`, `MonthYearDialogTest.kt`)

**Out of scope**:
- Any production `.kt` file
- Changing breakpoints, panel behavior, dialog UX
- Instrumentation / performance build tests

## Git workflow

- Branch: `test/028-cobertura-landscape-dialog`
- Commit: `test: layout >=600dp y dialogo mes/anio`
- No push unless instructed.

## Steps

### Step 1: Grep live tags

`Select-String -Path app/src/main/java/com/example/ui/screens/*.kt -Pattern "testTag|header_month|month_year"` → record exact tags for header and dialog controls. Use only tags that exist.

**Verify**: printed list includes header month trigger and dialog month cells (or STOP if dialog has no tags — then add tags only if you may touch production; default STOP and report).

### Step 2: Wide layout test

New file `MainScreenWideLayoutTest.kt` modeled on `MainScreenCalendarStabilityTest`:

- `@Config(qualifiers = "w600dp-h1024dp-xhdpi", sdk = [36])` (adjust to a valid Robolectric qualifier string; verify width ≥ 600dp with a bounds assert if needed).
- Compose `MainScreen` with cleared prefs + real `MainViewModel`.
- Assert: `month_pager` displayed **and** `day_detail_panel` displayed (side-by-side presence).
- Tap a day (or `viewModel.selectDate`) → panel still present / selected date updated as observable via existing tags.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*MainScreenWideLayoutTest*"` → pass.

### Step 3: MonthYearDialog test

New file `MonthYearDialogTest.kt`:

- Open dialog via header tag from Step 1.
- Assert dialog node exists; click a month cell; assert dialog dismissed and `viewModel.currentMonth` equals expected `YearMonth`.
- Year increment/decrement if buttons are tagged; otherwise one happy-path month pick is enough.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*MonthYearDialogTest*"` → pass.

### Step 4: Full suite

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` → exit 0.

## Test plan

- Wide: compose + both panes + selection.
- Dialog: open → pick month → VM month changes → dismiss.
- Pattern: `MainScreenCalendarStabilityTest`.

## Done criteria

- [x] At least one test uses qualifiers with width ≥ 600dp and asserts wide-branch nodes
- [x] At least one test opens month/year dialog and asserts `currentMonth` change
- [x] Zero production files modified (`git status`)
- [x] `.\gradlew.bat :app:testDebugUnitTest` exits 0 (71)
- [x] `plans/README.md` row 028 → DONE

## STOP conditions

- Header/dialog lack stable testTags and production edits would be required beyond adding a tag — STOP if policy is tests-only (default: STOP, report missing tags).
- Wide qualifier flaky across Robolectric versions after one retry.
- Drift vs excerpts.

## Maintenance notes

- If `isExpandedWidth` breakpoint changes, wide test must change with it.
- Dialog tests depend on header navigation — update together.
