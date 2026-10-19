# Plan 030: Micro-correcciones de UI (hoy, reduceMotion, leyenda de pago)

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. On any STOP condition, stop and report. When done, update
> `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- app/src/main/java/com/example/ui/screens/CalendarGrid.kt app/src/main/java/com/example/MainActivity.kt app/src/main/java/com/example/ui/anim/Motion.kt app/src/main/java/com/example/ui/screens/CalendarLegend.kt app/src/main/java/com/example/utils/PayDayConfig.kt README.md`
> On mismatch, STOP.

## Status

- **Priority**: P2
- **Effort**: S
- **Risk**: LOW
- **Depends on**: 029 if both touch `CalendarLegend.kt` (else parallel)
- **Category**: bug | tech-debt | docs
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 5 — correcciones menores de comportamiento

## Why this matters

Three small real bugs/debts: the grid freezes “today” for the lifetime of the page (`remember(Unit)`), reduced-motion is implemented twice (nav can diverge from the rest of the app), and the pay-day legend always advertises a feature that returns `null` outside 2026 while `README` claims pagos were retired. Fixes are O(1) per recomposition or constant-time — no measurable frame cost; the app remains fluid.

## Current state

**1. Frozen “today”**
- `CalendarGrid.kt:76` — `val today = remember(Unit) { LocalDate.now() }` — never refreshes until composition leaves composition.
- Contrast: `MainViewModel.goToToday()` / selected date use live `LocalDate.now()` (`MainViewModel.kt:75-77`).

**2. Dual reduced-motion**
- `MainActivity.kt:71-76` — inline `remember { Settings.Global.getFloat(..., ANIMATOR_DURATION_SCALE, 1f) == 0f }`.
- Canonical: `ui/anim/Motion.kt:9-18` `rememberReducedMotion()` used by `MainScreen` / `SettingsScreen`.
- Decision already rejected: non-reactive single read is OK (cosmetic); **duplication** is the finding.

**3. Pay legend / year cliff / README**
- `PayDayConfig.kt:8,13` — `PAY_YEAR = 2026`; other years → `null` (by design for data).
- `CalendarLegend.kt:83` — always shows `LegendItem(name = "Día de pago", ...)`.
- `README.md:4` — “pagos retirados (2026-09)” while plan 018 shipped official pay **markers** (not the retired payments/wallet feature).
- Grid/panel already hide markers when `getPayInfo` is null (`CalendarGrid` / `DayDetailPanel` payInfo).

**Not in this plan**: 2027 official pay tables (needs product data — see OUT list).

**Conventions**: animations stay `tween(150)` nav / `tween(400)` panel (by design — do not change). Commits: `fix:`, `chore:`.

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | JAVA_HOME / ANDROID_HOME as README | — |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |

## Scope

**In scope**:
- `ui/screens/CalendarGrid.kt` (today only)
- `MainActivity.kt` (reduceMotion call site)
- `ui/anim/Motion.kt` only if a tiny pure helper is needed (prefer reuse)
- `ui/screens/CalendarLegend.kt` (conditional pay item)
- `README.md` line about pagos (wording only)
- Optional test: legend hides pay item when year ≠ table year (compose test) if cheap

**Out of scope**:
- New pay-year data for 2027+
- Animation durations / Motion design tokens
- Making reduceMotion reactive to Settings changes (explicitly rejected earlier)
- SettingsScreen, migrations, dependencies

## Git workflow

- Branch: `fix/030-micro-ui`
- Commits: `fix: today no se congela con remember(Unit)`, `fix: reduceMotion unico via rememberReducedMotion`, `fix: leyenda de pago solo con datos del anio`
- No push unless instructed.

## Steps

### Step 1: Live “today” in the grid

Replace `remember(Unit) { LocalDate.now() }` with a plain `LocalDate.now()` in composition (or `remember(LocalDate.now())` — same effect: new day → new key when recomposition runs after date change).

Do **not** add a ticking timer or coroutine (no background work, no wake locks).

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*Calendar*" --tests "*MainScreen*"` → exit 0.

### Step 2: Single reduced-motion source

In `AppNavHost` (`MainActivity.kt`): delete the inline `Settings.Global` read; call `com.example.ui.anim.rememberReducedMotion()`.

Keep transition `tween` values unchanged (`150`).

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*MotionTest*"` → pass; compile OK.

### Step 3: Legend pay item only when data exists for the viewed month/year

Minimal approach that stays display-only:

- In `CalendarColorLegend` / `CalendarLegend` composable: pass the currently displayed `YearMonth` (from VM/`MainScreen` — check how legend is invoked) **or** a `showPayLegend: Boolean`.
- Show `LegendItem("Día de pago", ...)` only if any day in that month has `PayDayConfig.getPayInfo(...) != null` (cheap 28–31 call loop once per month change, already inside composition keyed by month — not per frame per cell).
- Alternative equally valid: `showPayLegend = PayDayConfig.getPayInfo(firstDayOfMonth) != null || …` — any non-null in month.

Do not remove `PayDayConfig` 2026 table.

**Verify**: unit suite green; if a compose test is easy, assert legend node absence for a 2027 month.

### Step 4: README wording

`README.md:4` — clarify: feature retirada = pagos/billetera; **marcadores oficiales de días de pago 2026** siguen en el calendario (plan 018). Do not invent retirement dates beyond what’s already documented.

**Verify**: visual read of the line; no command required beyond suite still green.

### Step 5: Full gate

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` && `.\gradlew.bat :app:testDebugUnitTest` → exit 0.

## Test plan

- Existing calendar/grid/header tests must stay green.
- Optional new: legend without pay item on non-2026 month (model after `HolidayMarkerTest` / `PayMarkerTest`).
- No screenshot goldens required in this plan.

## Done criteria

- [x] No `remember(Unit) { LocalDate.now() }` in `CalendarGrid.kt`
- [x] No direct `ANIMATOR_DURATION_SCALE` read in `MainActivity.kt` (only via `rememberReducedMotion`)
- [x] Pay legend item not shown when month has no pay data
- [x] README no longer implies pay markers were removed
- [x] No new timers/coroutines/background work
- [x] `.\gradlew.bat :app:testDebugUnitTest` exits 0 (74)
- [x] `plans/README.md` row 030 → DONE

## STOP conditions

- Legend API would require restructuring `MainScreen` layout beyond a parameter → STOP if change grows.
- Drift vs excerpts.
- Temptation to change animation timings → forbidden by design decisions.

## Maintenance notes

- When 2027 pay data lands (separate direction plan), legend logic already keys off data — just extend `PayDayConfig`.
- reduceMotion remains snapshot-on-compose by prior decision; do not “fix” reactivity without a new product ask.
