# Plan 007: Dividir MainScreen.kt (901 líneas) por responsabilidad

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/java/com/example/ui/screens/MainScreen.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P2
- **Effort**: M
- **Risk**: LOW
- **Depends on**: none
- **Category**: tech-debt
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

`MainScreen.kt` tiene 901 líneas y 7 responsabilidades (pantalla, panel arrastrable, grid, celda, leyenda, detalle día, diálogo mes/año). Es el archivo de mayor churn según `git log` y cada cambio de UI lo toca, generando conflictos y recomposiciones accidentales. Split mecánico (mover, no reescribir) lo hace navegable y reduce el blast radius. Riesgo LOW porque es movimiento puro verificado por tests de estabilidad existentes.

## Current state

`app/src/main/java/com/example/ui/screens/MainScreen.kt` hoy contiene (líneas aproximadas):

- `:68-305` `MainScreen` (Scaffold + pager + tablet/phone branches)
- `:307-403` `DayPanelSection` (private)
- `:405-492` `CalendarDaysGrid` (private) + `:494-571` `CalendarDayCell`, `:562-604` `DotIndicator`/`CalendarColorLegend`/`LegendItem`
- `:606-785` `DayDetailPanel` (`internal`, usado por tests vía `day_detail_panel`)
- `:788-901` `MonthYearSelectorDialog`
- `private val localeCR` (`:66`) usado por grid + panel + diálogo.
- Tests que importan de este archivo: `MainScreenCalendarStabilityTest.kt` usa `MainScreen`, `DayDetailPanel` (mismo paquete `com.example.ui.screens`).
- Convención: `testTag("month_pager"/"calendar_grid"/"day_detail_panel"/"day_panel_handle"/"today_button"/"settings_button")` — NO renombrar tags ni firmas públicas.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| UI stability tests | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest"` | exit 0 (6 tests) |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope** (crear; `MainScreen.kt` queda solo con `MainScreen` + `localeCR` si lo necesitan varios):

- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt` ← `CalendarDaysGrid` + `CalendarDayCell` + `DotIndicator` (+ `daysOfWeek`, hoy dentro del grid)
- `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt` ← `DayDetailPanel` (mantener `internal` + firma idéntica)
- `app/src/main/java/com/example/ui/screens/DayPanelSection.kt` ← `DayPanelSection` (private→internal si `MainScreen` lo usa desde otro archivo; misma firma)
- `app/src/main/java/com/example/ui/screens/CalendarLegend.kt` ← `CalendarColorLegend` + `LegendItem`
- `app/src/main/java/com/example/ui/screens/MonthYearDialog.kt` ← `MonthYearSelectorDialog`
- `app/src/main/java/com/example/ui/screens/MainScreen.kt` (adelgazar a `MainScreen` + imports)

**Out of scope** (NO tocar):

- Lógica de pager/anchors/cálculos (planes 004-006), estilos, textos, tags, animaciones `tween(150/400)` — mover verbatim
- `MonthPager.kt`, `DayPanelAnchors.kt`, `MainViewModel.kt`, tests (salvo imports si el paquete cambiara — NO cambiar paquetes: todo sigue en `com.example.ui.screens`)

## Git workflow

- Branch: `advisor/007-split-main-screen`
- Commits por archivo extraído (`refactor: extrae CalendarGrid de MainScreen`, …) para `git log --follow` limpio; o un commit si el tooling lo prefiere — documentarlo.
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Extraer grid + celda (el bloque más aislado)

Mueve verbatim `CalendarDaysGrid` + `CalendarDayCell` + `DotIndicator` a `CalendarGrid.kt` (mismo paquete, mismos imports necesarios: foundation, material3, `ShiftCalculator`, `CRHolidayConfig`, `java.time.*`). `MainScreen.kt` conserva el call-site intacto. Visibilidad: hoy `private` — pásalas a `internal` SOLO si el compilador lo exige desde otro archivo del mismo paquete (preferible mantener `private` donde se pueda; `CalendarDaysGrid` debe ser visible para `MainScreen`, así que `internal` es lo esperado).

**Verify**: `compileDebugKotlin` verde.

### Step 2: Extraer DayDetailPanel + Legend + Dialog + Section

En este orden (cada uno con su verify de compilación): `DayDetailPanel.kt` (mantén `internal fun DayDetailPanel` + defaults `modifier = Modifier.height(320.dp)`, `enableSwipeToClose = true`, `scrollEnabled = true`), `CalendarLegend.kt`, `MonthYearDialog.kt`, `DayPanelSection.kt`. Mueve `localeCR` a un `CalendarUiUtils.kt` interno o duplícalo como `private` por archivo si solo lo usa uno (elige: si ≥2 archivos lo usan, `internal val localeCR` en `CalendarUiUtils.kt`; hoy lo usan panel + grid + título de MainScreen, así que centralízalo).

**Verify**: tras cada extracción, `compileDebugKotlin` verde.

### Step 3: Adelgazar MainScreen.kt y correr estabilidad

`MainScreen.kt` final ≈ 250 líneas: `MainScreen` + imports + (si procede) nada más. Cero cambios de comportamiento: mismos `remember`/`LaunchedEffect`, mismos `testTag`, mismos `tween`.

**Verify**: `MainScreenCalendarStabilityTest` (6 tests) verde + suite completa verde. `wc`: `MainScreen.kt` < 350 líneas, ningún archivo nuevo > 300.

## Test plan

- Sin tests nuevos: la red es `MainScreenCalendarStabilityTest` (panel estable, swipe, drag, hidden-tab, tap estable) + suite.
- Si algún test importa símbolos movidos, el paquete idéntico lo evita; si falla un import, añade el import faltante (mismo paquete no lo necesita — sospecha si lo pide).

## Done criteria

- [ ] `testDebugUnitTest` exits 0 (incl. los 6 de estabilidad)
- [ ] `MainScreen.kt` < 350 líneas; 5 archivos nuevos existen con el contenido movido verbatim
- [ ] Cero cambios en tags, firmas públicas, textos, animaciones (`git diff -w` muestra solo moves + imports)
- [ ] Solo in-scope; fila 007 DONE

## STOP conditions

- El diff muestra cambios de lógica además de moves (p.ej. un `remember` con keys distintas o un `tween` cambiado) → revierte ese hunk; el plan es moves puros.
- `DayDetailPanel` deja de ser visible para el test (visibilidad) → hazla `internal` (no `public` innecesario); si ni así compila, para y reporta.
- Falla un test de estabilidad que pasaba antes del split → no lo "arregles" cambiando thresholds; revierte al estado previo del paso y reporta.

## Maintenance notes

- Desde aquí: grid→`CalendarGrid.kt`, detalle→`DayDetailPanel.kt`, diálogo→`MonthYearDialog.kt`. Nuevos componentes de calendario van en esos archivos, nunca de vuelta en `MainScreen.kt`.
- Revisor: revisar con `git diff --find-renames --stat` que son renames/moves; desconfiar de cualquier cambio conductual camuflado.
- Seguimiento natural: extraer ViewModel de UI state (no en este plan).
