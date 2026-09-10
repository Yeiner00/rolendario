# Plan 017: Lag horizontal del pager entre meses (medir primero, un cambio por vez)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat HEAD -- app/src/main/java/com/example/ui/screens/MainScreen.kt app/src/main/java/com/example/ui/screens/CalendarGrid.kt app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt app/src/main/java/com/example/utils/ShiftCalculator.kt app/src/main/java/com/example/utils/CRHolidayConfig.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: S-M (S si la medición apunta a preload; M si apunta a recomposición)
- **Risk**: MEDIUM (tocar preload/recomposición puede reintroducir el jank que `d1cf4ae` quitó)
- **Depends on**: none (016 ya mergeado en `4b99162`; este plan parte de ahí)
- **Category**: perf (fluidez gesto horizontal)
- **Planned at**: commit `4b99162`, 2026-09-08

## Why this matters

Reporte: "al moverlo horizontalmente para moverme entre mes también se lagea, si esta app es en teoría muy sencilla es un maldito calendario nada más".
Investigación estática previa (solo lectura, rama 016) DESCARTÓ la capa de datos como culpable:

- `ShiftCalculator.calculateGridIsWork` (`ShiftCalculator.kt:66-75`): un solo `resolve` + 42 restos de módulo. Barato.
- `CRHolidayConfig.getHolidayForDate` (`CRHolidayConfig.kt:21-47`): cadena `when` de fechas fijas + Pascua cacheada (mapa acotado a 5 años). Barato.
- `MainViewModel.selectMonth` (`MainViewModel.kt:71-73`): solo `_currentMonth.value = yearMonth`, sin IO. Barato.

Sospechoso restante (NO confirmado, por eso este plan mide primero): con `beyondViewportPageCount = 0` cada mes nuevo compone su grid de 42 celdas (~200 nodos con `clickable`+`semantics`) DURANTE el gesto en vez de en idle. Pero `d1cf4ae` puso `0` a propósito para quitar jank — cambiarlo a ciegas puede revertir aquel fix. **Este plan prohíbe adivinar: medir → un cambio → medir → revertir si no mejora.**

## Current state

`MainScreen.kt:229-244` (tablet) y `:259-274` (phone) — ambas ramas:

```kotlin
HorizontalPager(
    state = pagerState,
    beyondViewportPageCount = 0,
    modifier = Modifier.weight(1f).fillMaxWidth().testTag("month_pager"),
    key = { page -> monthForPage(anchorMonth, page).toString() }
) { page ->
    val month = monthForPage(anchorMonth, page) // YearMonth NUEVO por recomposición
    CalendarDaysGrid(
        currentMonth = month,
        selectedDate = selectedDate,
        config = config,
        isExpanded = true,
        onDayClick = onDayClick, // estable: remember(viewModel) en MainScreen.kt:81
        modifier = Modifier.fillMaxSize()
    )
}
```

`CalendarGrid.kt:79-88` — `baseDays` se calcula EN composición al estrenar mes:

```kotlin
val baseDays = remember(currentMonth, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
    ...
    val isWorkList = ShiftCalculator.calculateGridIsWork(dates, config)
    List(42) { i -> Triple(dates[i], isWorkList[i], CRHolidayConfig.getHolidayForDate(dates[i])) }
}
```

`CalendarGrid.kt:127-144` — cada celda recibe `modifier` recién construido (`Modifier.weight(1f).fillMaxHeight()`), lo que dificulta el skipping:

```kotlin
key(date, isWork, holidayName, isSelected) {
CalendarDayCell(
    ...
    modifier = if (isExpanded) {
        Modifier.weight(1f).fillMaxHeight()
    } else {
        Modifier.weight(1f).aspectRatio(1f)
    }
)
}
```

Guards pager↔ViewModel ya correctos (`MainScreen.kt:93-112`): no animar durante `isScrollInProgress`, salto instantáneo si >1 mes. NO tocar.

Tests que protegen la zona: `MainScreenCalendarStabilityTest` (6 tests, tags `month_pager`/`calendar_grid`/`day_detail_panel`/`day_panel_handle`) + `MonthPagerTest` (4) + perf tests (`ShiftCalculatorPerfTest` 2, `CRHolidayConfigPerfTest` 3). NO renombrar tags.

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Pager unit | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.calendar.MonthPagerTest"` | exit 0 (4 tests) |
| UI estabilidad | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest"` | exit 0 (6 tests) |
| Perf calc | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.utils.ShiftCalculatorPerfTest" --tests "com.example.utils.CRHolidayConfigPerfTest"` | exit 0 (5 tests) |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 (49 tests) |

`$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` y `$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` si Gradle lo pide (ver `AGENTS.md`).

## Scope

**In scope** (autoriza tocar `app/src` SOLO estos archivos, Y SOLO el cambio que la medición justifique):

- `app/src/main/java/com/example/ui/screens/MainScreen.kt` — SOLO `beyondViewportPageCount` del pager (Task 2) si la medición lo justifica.
- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt` — SOLO estabilizar params de celda / hoist de `baseDays` (Tasks 3-4) si la medición lo justifica.
- Tests de estabilidad/perf existentes (lectura + ejecución; tests nuevos SOLO si aparece un helper puro extraíble, estilo plan 016).

**Out of scope** (NO tocar):

- Guards pager↔ViewModel (`settledPage`, `isScrollInProgress`, salto instantáneo >1 mes), `key` del pager, `TOTAL_MONTH_PAGES`, thresholds, `tween 150/400ms`.
- `ShiftCalculator.kt`, `CRHolidayConfig.kt`, `MainViewModel.kt` (ya baratos; si la medición los inculpa contra la evidencia actual → STOP y reporta, no los reescribas aquí).
- `DayPanelSection.kt`/`DayDetailPanel.kt` (plan 016, ya verde), `*.kts`, `*.toml`, Room/DB, dependencias podadas, features retiradas, tags de test.

## Git workflow

- Branch: `perf/017-pager-lag`
- Commits por cambio medido (`perf: preload vecinos del pager a 1`, …) una sola área por commit; cada commit lleva su medición antes/después en el mensaje o en el reporte.
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Task 0: Reporte de skippability del compilador (diagnóstico, CERO cambios finales)

Mide sin el teléfono: el reporte dice qué composables son restartable/skippable y qué params son inestables.

- [ ] **Step 1**: Añade TEMPORALMENTE a `app/build.gradle.kts` el destino de reportes del plugin Compose (según el plugin que use el proyecto: bloque `composeCompiler { reportsDestination = ...; metricsDestination = ... }` o equivalente; inspecciona el archivo y `gradle/libs.versions.toml` primero). No commitees este cambio JAMÁS.
- [ ] **Step 2**: `compileDebugKotlin` y lee en `app/build/compose-reports/` (o destino configurado) los ficheros `*-composables.txt` / `*-classes.txt`: anota para `CalendarDaysGrid`, `CalendarDayCell`, `DayPanelSection`, `DayDetailPanel`: restartable? skippable? params inestables (¿`currentMonth: YearMonth`? ¿`modifier`?).
- [ ] **Step 3**: REVIERTE el `*.kts` (`git checkout -- app/build.gradle.kts`). El diff final de este Task debe ser VACÍO.
- [ ] **Step 4**: Veredicto de una línea: `skip-ok` (todo skipeable → el costo NO es recomposición, ir a Task 4/medición) o `skip-roto:<params>` (lista de params inestables → ir a Task 3).

**Verify**: `git status --short` no muestra `*.kts` modificados al terminar. Si el plugin del proyecto no soporta reportes sin bump de dependencias → STOP (no bumpear nada en este plan).

### Task 1: Medir en dispositivo (OBLIGATORIO, cero cambios de código)

Sin medición no hay Task 2/3/4. Robolectric NO sirve para perf — solo vale dispositivo físico.

- [ ] **Step 1**: En el teléfono, activa `Opciones de desarrollador → Perfil de renderizado GPU → En pantalla como barras`. Abre la app en debug (`.\gradlew.bat :app:installDebug` + abrir, o Android Studio Run).
- [ ] **Step 2**: Desliza lento entre meses 5 veces y luego un fling rápido de 3+ meses. Anota: ¿las barras superan la línea de 16ms? ¿En qué momento exacto (al INICIAR el arrastre a un mes nuevo = composición, o DURANTE el desplazamiento continuo = dibujo/medición)?
- [ ] **Step 3**: Repite con `Opciones de desarrollador → Mostrar actualizaciones de diseño` si sospechas re-layout, y anota si el grid parpadea entero al cambiar de mes (recomposición de páginas vivas) o solo al estrenar mes (primera composición).
- [ ] **Step 4**: Registra el veredicto en UNA línea: `composición-estreno` (jank solo al entrar a mes nuevo) / `recomposición-vivas` (jank también en meses ya visitados al hacer tap o al asentar) / `dibujo-medición` (barras altas sin relación con meses nuevos) / `no-repro` (no hay jank medible en este dispositivo).

**Verify**: veredicto escrito antes de seguir. Si `no-repro` o no hay dispositivo → STOP (ver STOP conditions), no ejecutes Tasks 2-4.

### Task 2: SOLO si veredicto = `composición-estreno` → preload de vecinos a 1

Hipótesis a probar (una sola): con `beyondViewportPageCount = 0` el mes entrante se compone durante el gesto; con `1` se precompone en idle.

- [ ] **Step 1**: En `MainScreen.kt`, cambia `beyondViewportPageCount = 0` → `1` en AMBAS ramas (tablet `:232` y phone `:261`). Nada más.
- [ ] **Step 2**: `compileDebugKotlin` verde.
- [ ] **Step 3**: Corre pager unit (4) + estabilidad (6) + perf calc (5). Todo verde.
- [ ] **Step 4**: Repite la medición del Task 1 (mismo gesto, mismo teléfono). ¿Bajaron las barras al estrenar mes? ¿Empeoró el arranque / el settle (más composición en idle)?
- [ ] **Step 5**: Si mejora SIN regresión → commit `perf: pager precompone vecinos (beyondViewport 1)`. Si NO mejora o regresa → `git checkout -- app/src/main/java/com/example/ui/screens/MainScreen.kt`, anota "preload 1 sin efecto" y pasa al Task 3 (solo si el Task 1 también mostró `recomposición-vivas`; si no, STOP).

**Verify**: medición antes/después anotada + tests verdes. Prohibido añadir cachés, batching o `key` nuevas en este Task.

### Task 3: SOLO si veredicto incluye `recomposición-vivas` → estabilizar params de celda

Hipótesis a probar (una sola): `CalendarDayCell` nunca skipea porque `modifier` y `currentMonth` son instancias nuevas por recomposición, así que cada tap/settle recompone 42×N celdas.

- [ ] **Step 1**: Hoistea el `modifier` de celda fuera del loop: calcula `val cellModifier = if (isExpanded) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f).aspectRatio(1f)` UNA vez por `CalendarDaysGrid` (no por celda) y pásalo como `modifier = cellModifier`. (Nota: `weight` solo es válido dentro de `RowScope` — el loop ya está dentro del `Row`, así que hoistear la EXPRESIÓN al cuerpo del grid pero FUERA del `for` mantiene el receiver; si el compilador protesta, revierte este sub-paso y anótalo.)
- [ ] **Step 2**: `compileDebugKotlin` verde + estabilidad (6) verde. Si algún test falla → revierte y STOP (no "arregles" el test).
- [ ] **Step 3**: Medición del Task 1 enfocada en tap de día y settle: ¿siguen las barras altas en meses ya visitados?
- [ ] **Step 4**: Si mejora → commit `perf: modifier de celda estable por grid`. Si no → revierte el archivo y anótalo.

**Verify**: diff muestra SOLO el hoist del modifier; textos, tamaños, tags intactos. Prohibido cambiar `CalendarDayCell` por dentro en este Task.

### Task 4: SOLO si la medición inculpa `baseDays` en el hilo UI → sacarlo de composición

Hipótesis a probar (una sola, último recurso): aunque cada lookup es barato, 42×(fechas + turno + feriado) en el frame del gesto tumba frames en gama baja.

- [ ] **Step 1**: Envuelve `baseDays` en `produceState(initialValue = emptyList(), currentMonth, config.workDays, config.freeDays, config.referenceDate, config.referenceType)` con el cálculo en `Dispatchers.Default` (mismo patrón que el plan `ad56001` H3 usó para el índice). Muestra grid vacío/`Spacer` mientras `value.isEmpty()` (un frame como máximo en la práctica).
- [ ] **Step 2**: `compileDebugKotlin` verde + suite completa verde (49). Si `tap day keeps panel height stable` o `calendar grid has test tag` fallan → revierte y STOP.
- [ ] **Step 3**: Medición en gama baja si es posible; si no hay mejora medible → REVIERTE (complejidad sin ganancia = deuda).
- [ ] **Step 4**: Si mejora → commit `perf: baseDays del grid en Default via produceState`.

**Verify**: suite verde + medición antes/después. Prohibido tocar `ShiftCalculator`/`CRHolidayConfig` en este Task (si ellos son el costo, es otro plan con sus perf tests como red).

## Test plan

- Red existente (NO renombrar tags): `MonthPagerTest` (4) + `MainScreenCalendarStabilityTest` (6) + perf calc (5) + suite (49).
- La "prueba" principal de este plan es la medición en dispositivo (barras GPU antes/después por Task). Sin ella, ningún cambio se commitea.
- Tests nuevos SOLO si un Task extrae un helper puro (estilo `heightForOffset` del plan 016, TDD rojo→verde).

## Done criteria

- [ ] Veredicto de medición del Task 1 escrito (una línea).
- [ ] Cada cambio commiteado lleva medición antes/después que lo justifica; los que no mejoraron están revertidos y anotados.
- [ ] Suite `testDebugUnitTest` verde (49 + nuevos si los hay); tags, textos, tamaños, `tween` y guards del pager intactos.
- [ ] Solo archivos in-scope; fila 017 DONE en `plans/README.md`.

## STOP conditions

- No hay dispositivo físico disponible o veredicto = `no-repro` → para y reporta; NO ejecutes Tasks 2-4 a ciegas (prohibido "probar por si acaso").
- Cualquier test de estabilidad/pager/perf que pasaba falla tras un Task → revierte ese Task completo y reporta (no cambies thresholds, duraciones, gestos del test ni tags).
- La medición inculpa `ShiftCalculator`/`CRHolidayConfig`/`MainViewModel` contra la evidencia de este plan → para y reporta (sería plan nuevo con su propia red de perf tests, no un apaño aquí).
- Tentación de tocar `*.kts`, `*.toml`, Room/DB, settings, dependencias podadas o features retiradas → fuera de scope, para y reporta.
- Un Task mejora el swipe pero regresa el arranque/settle (o viceversa) → revierte y anota el trade-off; no lo commitees "porque mejora algo".
- Más de UN cambio sin medir entre medias → revierte al último estado medido (este plan es un cambio por vez o nada).

## Maintenance notes

- Regla permanente: el pager NO se toca sin barras GPU antes/después. `d1cf4ae` (preload 0) y este plan (quizá preload 1) son decisiones de medición, no de gusto — la que valga es la última medida, anotada en el commit.
- Si el veredicto fue `dibujo-medición`, el camino no es este plan: perfilar overdraw/elevaciones/bordes (el grid ya evita borders salvo selección/today por `CalendarGrid.kt:180-184`).
- Revisor: cada commit `perf:` debe enlazar su medición; un commit sin medición se revierte.
