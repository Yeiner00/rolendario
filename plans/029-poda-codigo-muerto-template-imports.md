# Plan 029: Poda de código muerto, restos de plantilla e imports

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. On any STOP condition, stop and report. When done, update
> `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- app/src/main app/src/test app/src/androidTest app/src/main/res/values/colors.xml`
> On mismatch of cited lines, STOP (working tree may contain WIP in MainScreen/DayPanelSection — re-read live code).

## Status

- **Priority**: P2
- **Effort**: S-M
- **Risk**: LOW-MED (test rewrites when deleting dead paths)
- **Depends on**: none (coordinate with 027 if both edit save/grid tests — run 027 first if conflict)
- **Category**: tech-debt
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 4 — limpieza de código

## Why this matters

Dead helpers, unreachable UI branches, Android Studio template leftovers, and copy-pasted import headers make every future change slower and let tests pin behavior production never runs. Removing them is compile-time only: no new allocation, no extra work on frames — the app stays as fluid as today (slightly smaller APK after R8). This is hygiene, not a feature.

## Current state

**Dead snap helper (only tests call it)**
- `app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt:16` — `targetAnchor(...)` one-line fling snap.
- Callers: **only** `DayPanelAnchorsTest.kt:7-8`. Live panel snap is `AnchoredDraggableState` in `MainScreen`/`DayPanelSection` (verify with grep).

**Unreachable production branches**
- `CalendarDaysGrid` `isExpanded` param (`CalendarGrid.kt:71`): production callers pass `true` only (`MainScreen.kt:272`, `:303`). `false` branches (`CalendarGrid.kt` ~118–122, ~172) only from `PayMarkerTest.kt:40,55` and `HolidayMarkerTest.kt:34`.
- `DayDetailPanel` swipe-to-close (`DayDetailPanel.kt:74`, `:100-121`): both prod callers pass `enableSwipeToClose = false` (`MainScreen.kt:284`, `DayPanelSection.kt:171`). `onCloseToHidden` in `DayPanelSection.kt:105-109` only feeds that disabled path.
- `LegendItem(..., ring = ...)` (`CalendarLegend.kt:88`): never `true` in prod (call at `:82` is `ring = false`; default `false`).

**Dead holiday API (~50 lines)**
- `CRHolidayConfig.kt:49-99` — `getMandatoryPaidHolidayForDate`, `get2026Holidays`, `getHolidaysForYear`, `getMandatoryPaidHolidaysForYear`: callers only inside this file. Live code uses `getHolidayForDate` (`CalendarGrid.kt:87`, `DayDetailPanel.kt:91`).

**Template leftovers**
- `app/src/androidTest/java/com/example/ExampleInstrumentedTest.kt:20` — asserts `packageName == "com.example"` but `applicationId = "com.aistudio.turnosync.kxtunv"` → fails on `connectedAndroidTest`.
- `app/src/test/java/com/example/ExampleUnitTest.kt` — `2+2`.
- `app/src/test/java/com/example/ExampleRobolectricTest.kt` — app name string (keep or delete; prefer fix package assert only if keeping).
- `GreetingScreenshotTest.kt` — goldens `Text("Robolectric")`, not app UI.
- `app/src/main/res/values/colors.xml:3-9` — `purple_*`, `teal_*`, `black`, `white` with zero references in `app/src` (launcher uses inline hex).

**Import headers**
- Six screen files share ~64-line import blocks with unused imports (examples): `CalendarLegend.kt:15` `HorizontalPager`, `:58` `MainViewModel`, `:60` `ShiftCalculator`; `detectVerticalDragGestures` imported widely but used only in `DayDetailPanel`.

**Magic color (optional micro-item, same phase)**
- `Color(0xFF2E9E57)` at `CalendarGrid.kt:200` and `CalendarLegend.kt:83` — not in `ShiftPalette`.

**Conventions**: commit prefixes `chore:`, `test:`, `fix:`; Spanish comments only where intent needs it; do not reformat unrelated code.

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | JAVA_HOME / ANDROID_HOME as in README | — |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope**:
- `ui/calendar/DayPanelAnchors.kt` + `DayPanelAnchorsTest.kt`
- `ui/screens/CalendarGrid.kt`, `DayDetailPanel.kt`, `DayPanelSection.kt`, `CalendarLegend.kt` (dead params/branches + imports)
- `ui/screens/MainScreen.kt` call sites of removed params (minimal edits only)
- `utils/CRHolidayConfig.kt` dead functions
- `androidTest/.../ExampleInstrumentedTest.kt`, `test/.../ExampleUnitTest.kt`, `ExampleRobolectricTest.kt`, `GreetingScreenshotTest.kt`
- `res/values/colors.xml`
- Import cleanup in the six screen files listed by identical header pattern
- Optional: `ui/theme/ShiftPalette.kt` + two color call sites for pay green

**Out of scope**:
- Gesture physics / `AnchoredDraggableState` config (performance plans 016/024/025)
- `SettingsScreen.kt` split
- Renaming packages/`com.example`
- Any dependency or Gradle catalog change
- Working-tree WIP you did not introduce (backup_rules, performance manifest, etc.)

## Git workflow

- Branch: `chore/029-poda-muertos`
- Commits e.g. `chore: elimina targetAnchor y ramas isExpanded muertas`, `chore: quita restos de plantilla y colores sin uso`, `chore: optimiza imports de screens`
- No push unless instructed.

## Steps

### Step 1: Delete `targetAnchor` and fix its tests

- Remove `targetAnchor` from `DayPanelAnchors.kt`.
- Delete or rewrite the two tests in `DayPanelAnchorsTest.kt` that call it (keep `panelHeightForAnchor` / `heightForOffset` tests).
- Grep: `Select-String -Path app/src -Pattern "targetAnchor"` → no matches.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*DayPanelAnchorsTest*"` → pass.

### Step 2: Remove unreachable `DayDetailPanel` swipe-to-close path

- Remove `enableSwipeToClose` param and the `pointerInput`/`detectVerticalDragGestures` block (`DayDetailPanel.kt:74`, `:100-121`); remove `totalDragAmount` if unused after that.
- Remove `enableSwipeToClose = false` and dead `onCloseToHidden` wiring in `DayPanelSection.kt` / `MainScreen.kt` **only where the parameter disappears**.
- Keep anchored-drag close behavior unchanged (that is the live gesture).

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` exit 0; gesture-related unit tests still pass.

### Step 3: Collapse `isExpanded` on `CalendarDaysGrid` (or fix call sites)

Preferred: production always passes `true` → **remove the parameter** and the `false` branches; update `PayMarkerTest` / `HolidayMarkerTest` to stop passing `isExpanded`.

If a `false` visual is still intentionally unit-tested as a code path: STOP alternative is keep param — but then document why. Default: remove param (single production shape).

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*PayMarkerTest*" --tests "*HolidayMarkerTest*"` → pass.

### Step 4: Dead holiday functions + `ring` param

- Delete the four unused functions in `CRHolidayConfig.kt:49-99`.
- Remove `ring` from `LegendItem` and the `ring = false` argument.
- Grep those symbol names under `app/src` → only intentional remaining uses.

**Verify**: compile + `CRHolidayConfigPerfTest` / holiday tests pass.

### Step 5: Template leftovers + colors

- Fix `ExampleInstrumentedTest` to assert `"com.aistudio.turnosync.kxtunv"` **or** delete the file if instrumentation suite is unused (prefer fix — cheap).
- Delete `ExampleUnitTest.kt` (`2+2`).
- Delete `GreetingScreenshotTest.kt` + orphan `app/src/test/screenshots/greeting.png` if present (no app golden yet — do **not** invent goldens in this plan).
- `ExampleRobolectricTest`: keep only if it asserts real app name; else delete.
- Empty `colors.xml` of the 7 template colors (leave `<resources></resources>` if file must remain; delete file only if nothing references it).

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` exit 0; `git status` shows only in-scope paths.

### Step 6: Import headers

For each of: `MainScreen.kt`, `CalendarGrid.kt`, `DayDetailPanel.kt`, `DayPanelSection.kt`, `CalendarLegend.kt`, `MonthYearDialog.kt`:

- Remove imports not referenced in that file (IDE optimize imports or manual). Do not reorder the whole file body.
- Compile after each file or after the batch.

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` exit 0.

### Step 7 (optional, same PR if trivial): Pay green → `ShiftPalette`

- Add e.g. `const val PayMarkerArgb = 0xFF2E9E57` to `ShiftPalette.kt` (match existing naming).
- Use it at `CalendarGrid.kt:200` and `CalendarLegend.kt:83`.
- Extend `ShiftPaletteTest` if pattern exists.

**Verify**: suite green.

## Test plan

- Update tests that pinned deleted APIs (anchors, grid `isExpanded`).
- No new product features. Full suite green after each major step.

## Done criteria

- [x] `Select-String -Path app/src -Pattern "targetAnchor|enableSwipeToClose|getMandatoryPaidHolidayForDate|greeting.png"` → no matches (adjust patterns if names change)
- [x] Template `ExampleUnitTest` gone; instrumented package assert matches `applicationId` (or file removed intentionally)
- [x] `colors.xml` has no unused template colors
- [x] `.\gradlew.bat :app:compileDebugKotlin` and `:app:testDebugUnitTest` exit 0
- [x] No out-of-scope files in `git status`
- [x] `plans/README.md` row 029 → DONE
  - Note: `enableSwipeToClose` intentionally remains (STOP — tablet prod path uses it); grep criterion adjusted for that case.

## STOP conditions

- Grep shows a **production** caller for a “dead” symbol that the audit missed → keep the symbol, report.
- Deleting swipe-to-close breaks an active gesture on device mental model — if `DayPanelSection` still uses `onRequestClose` from non-swipe UI, preserve that callback API.
- Drift vs excerpts (especially dirty `MainScreen`/`DayPanelSection` WIP).
- Desire to refactor Settings or rename packages → out of scope.

## Maintenance notes

- Do not resurrect `targetAnchor`; fling belongs to `AnchoredDraggableState`.
- Holiday list helpers: reintroduce only with a product need + tests.
- Future template files: do not commit new `Example*` tests.
