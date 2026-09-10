# Plan 018: Días de pago Activos 2026 (badge ₡ + tarjeta + leyenda)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat HEAD -- app/src/main/java/com/example/ui/screens/CalendarGrid.kt app/src/main/java/com/example/ui/screens/DayDetailPanel.kt app/src/main/java/com/example/ui/screens/CalendarLegend.kt app/src/main/java/com/example/utils/CRHolidayConfig.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: S
- **Risk**: LOW (código nuevo aislado + espejo de patrones probados; cero DB)
- **Depends on**: none (spec `docs/superpowers/specs/2026-09-08-pay-days-design.md`, aprobada)
- **Category**: feat (nueva info, sin resucitar lo podado en `0f5988b`/plan 002)
- **Planned at**: commit `7e2199b`, 2026-09-08

## Why this matters

Tabla oficial MEP de pagos 2026 (Activos) en el calendario, con la restricción dura de no dañar el rendimiento (skip por identidad del plan 017, lookups baratos). Diseño aprobado: tabla estática espejo de `CRHolidayConfig` — NO tabla Room, NO settings, NO toggle (un toggle exigiría migración v6).

## Current state

- `CRHolidayConfig.getHolidayForDate` (`utils/CRHolidayConfig.kt:21-47`): `when` fijo + Pascua cacheada. `PayDayConfig` lo espeja sin Pascua.
- `CalendarGrid.kt:79-88`: `baseDays = remember(...)` devuelve `List<Triple<LocalDate, Boolean, String?>>`; `:125` desestructura `val (date, isWork, holidayName)`; `:127` `key(date, isWork, holidayName, isSelected)`; celda `RowScope.CalendarDayCell(:148-158)` con `holidayName: String?` y `:164 hasHolidayDot`.
- `DayDetailPanel.kt:91` `holidayName = remember(selectedDate)`; `:208-242` tarjeta de feriado (`errorContainer`, icono Star, tag implícito por textos).
- `CalendarLegend.kt:80-82`: 3 `LegendItem` (work, free, Feriado con `ring = true`).
- Tests espejo: `CRHolidayConfigPerfTest` (bulk 42×20 < 2000ms), `HolidayMarkerTest` (tag `holiday_marker` con `useUnmergedTree = true` porque la celda tiene clickable).
- Suite actual: 49 tests verdes.

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Pay unit+perf | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.utils.PayDayConfigTest" --tests "com.example.utils.PayDayConfigPerfTest"` | exit 0 (5 tests) |
| Pay UI | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.PayMarkerTest"` | exit 0 (4 tests) |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 (49+9=58 tests) |
| Instalar | `.\gradlew.bat :app:installDebug` | Installed on 1 device |

`$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` y `$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` si Gradle lo pide.

## Scope

**In scope** (autoriza tocar `app/src` SOLO esto):

- CREAR `app/src/main/java/com/example/utils/PayDayConfig.kt` (Task 1).
- CREAR `app/src/test/java/com/example/utils/PayDayConfigTest.kt` + `app/src/test/java/com/example/utils/PayDayConfigPerfTest.kt` (Task 1).
- CREAR `app/src/test/java/com/example/ui/screens/PayMarkerTest.kt` (Tasks 2-3).
- MODIFICAR `app/src/main/java/com/example/ui/screens/CalendarGrid.kt` (Task 2: pay en `baseDays` + badge).
- MODIFICAR `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt` (Task 3: tarjeta).
- MODIFICAR `app/src/main/java/com/example/ui/screens/CalendarLegend.kt` (Task 3: fila leyenda).

**Out of scope** (NO tocar):

- `ShiftConfig.kt`, `AppDatabase.kt` (CERO migración; si algo la exige → STOP), `MainViewModel.kt`, `MainScreen.kt`, `SettingsScreen.kt`, MonthPager/anchors, `tween`, thresholds, tags existentes, `*.kts`, `*.toml`, features retiradas.

## Git workflow

- Branch: `feat/018-pay-days`
- Commits: `feat: tabla estatica de pagos Activos 2026 + tests` (Task 1) · `feat: badge de pago en grid` (Task 2) · `feat: tarjeta de pago en detalle + leyenda` (Task 3). Una sola área por commit.
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Task 1: `PayDayConfig` + unit + perf (TDD)

**Files:**
- Create: `app/src/main/java/com/example/utils/PayDayConfig.kt`
- Create: `app/src/test/java/com/example/utils/PayDayConfigTest.kt`
- Create: `app/src/test/java/com/example/utils/PayDayConfigPerfTest.kt`

- [ ] **Step 1: Escribe el test unitario (falla: no existe la clase)**

```kotlin
package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PayDayConfigTest {
    @Test fun `quincenas de enero`() {
        assertEquals("Activos · primera quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 13)))
        assertEquals("Activos · segunda quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 28)))
    }
    @Test fun `especiales`() {
        assertEquals("Salario Escolar", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 23)))
        assertEquals("Aguinaldo", PayDayConfig.getPayInfo(LocalDate.of(2026, 12, 4)))
    }
    @Test fun `resto de quincenas del año`() {
        val expected = mapOf(
            LocalDate.of(2026, 2, 13) to "Activos · primera quincena",
            LocalDate.of(2026, 2, 25) to "Activos · segunda quincena",
            LocalDate.of(2026, 3, 13) to "Activos · primera quincena",
            LocalDate.of(2026, 3, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 4, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 4, 27) to "Activos · segunda quincena",
            LocalDate.of(2026, 5, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 5, 27) to "Activos · segunda quincena",
            LocalDate.of(2026, 6, 12) to "Activos · primera quincena",
            LocalDate.of(2026, 6, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 7, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 7, 28) to "Activos · segunda quincena",
            LocalDate.of(2026, 8, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 8, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 9, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 9, 28) to "Activos · segunda quincena",
            LocalDate.of(2026, 10, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 10, 28) to "Activos · segunda quincena",
            LocalDate.of(2026, 11, 13) to "Activos · primera quincena",
            LocalDate.of(2026, 11, 26) to "Activos · segunda quincena",
            LocalDate.of(2026, 12, 14) to "Activos · primera quincena",
            LocalDate.of(2026, 12, 24) to "Activos · segunda quincena"
        )
        expected.forEach { (date, label) -> assertEquals(label, PayDayConfig.getPayInfo(date)) }
    }
    @Test fun `dias normales y otros años devuelven null`() {
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 15)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2026, 9, 7)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2025, 1, 13)))
        assertNull(PayDayConfig.getPayInfo(LocalDate.of(2027, 12, 24)))
    }
}
```

- [ ] **Step 2: Corre y verifica que falla** con `Unresolved reference 'PayDayConfig'`.

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.utils.PayDayConfigTest"`
Expected: FAIL en compilación (`Unresolved reference`).

- [ ] **Step 3: Implementación mínima**

```kotlin
package com.example.utils

import java.time.LocalDate
import java.time.Month

/** Fechas oficiales de pago 2026 (Activos MEP): tabla fija, sin DB. */
object PayDayConfig {
    const val PAY_YEAR = 2026
    const val FIRST_PAY = "Activos · primera quincena"
    const val SECOND_PAY = "Activos · segunda quincena"

    fun getPayInfo(date: LocalDate): String? {
        if (date.year != PAY_YEAR) return null
        val day = date.dayOfMonth
        return when (date.month) {
            Month.JANUARY -> when (day) {
                13 -> FIRST_PAY
                28 -> SECOND_PAY
                23 -> "Salario Escolar"
                else -> null
            }
            Month.FEBRUARY -> when (day) { 13 -> FIRST_PAY; 25 -> SECOND_PAY; else -> null }
            Month.MARCH -> when (day) { 13 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.APRIL -> when (day) { 14 -> FIRST_PAY; 27 -> SECOND_PAY; else -> null }
            Month.MAY -> when (day) { 14 -> FIRST_PAY; 27 -> SECOND_PAY; else -> null }
            Month.JUNE -> when (day) { 12 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.JULY -> when (day) { 14 -> FIRST_PAY; 28 -> SECOND_PAY; else -> null }
            Month.AUGUST -> when (day) { 14 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.SEPTEMBER -> when (day) { 14 -> FIRST_PAY; 28 -> SECOND_PAY; else -> null }
            Month.OCTOBER -> when (day) { 14 -> FIRST_PAY; 28 -> SECOND_PAY; else -> null }
            Month.NOVEMBER -> when (day) { 13 -> FIRST_PAY; 26 -> SECOND_PAY; else -> null }
            Month.DECEMBER -> when (day) {
                14 -> FIRST_PAY
                24 -> SECOND_PAY
                4 -> "Aguinaldo"
                else -> null
            }
        }
    }
}
```

- [ ] **Step 4: Test de perf (espejo exacto del de feriados)**

```kotlin
package com.example.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PayDayConfigPerfTest {
    @Test fun `bulk pay lookup for grid is fast`() {
        val start = LocalDate.of(2026, 1, 1).minusDays(10)
        val dates = List(42) { start.plusDays(it.toLong()) }
        val t0 = System.nanoTime()
        repeat(20) {
            dates.forEach { PayDayConfig.getPayInfo(it) }
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000
        assertEquals("Activos · primera quincena", PayDayConfig.getPayInfo(LocalDate.of(2026, 1, 13)))
        assertTrue("pay grid too slow: ${elapsedMs}ms", elapsedMs < 2000)
    }
}
```

- [ ] **Step 5: Verde + commit**

Run: pay unit+perf (tabla de comandos). Expected: exit 0 (5 tests: 4 unit + 1 perf).

```bash
git add app/src/main/java/com/example/utils/PayDayConfig.kt app/src/test/java/com/example/utils/PayDayConfigTest.kt app/src/test/java/com/example/utils/PayDayConfigPerfTest.kt
git commit -m "feat: tabla estatica de pagos Activos 2026 + tests"
```

### Task 2: Badge ₡ en el grid (TDD UI)

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/CalendarGrid.kt:79-88, 125-140, 148-213`
- Create: `app/src/test/java/com/example/ui/screens/PayMarkerTest.kt`

- [ ] **Step 1: Test UI en rojo** — crea `PayMarkerTest.kt` (espejo de `HolidayMarkerTest`, mismo runner/s `sdk = [36]`, mismo `ShiftConfig` fake):

```kotlin
package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PayMarkerTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun fakeConfig() = ShiftConfig(
        workDays = 8, freeDays = 8, referenceDate = "2026-05-19",
        referenceType = ReferenceType.WORK, workLabel = "Trabajo", freeLabel = "Libre"
    )

    private fun payMarkers() =
        composeTestRule.onAllNodesWithTag("pay_marker", useUnmergedTree = true).fetchSemanticsNodes()

    @Test
    fun `enero muestra badges de pago`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 1),
                    selectedDate = LocalDate.of(2026, 1, 15),
                    config = fakeConfig(), isExpanded = false, onDayClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(payMarkers().size >= 3) // 13, 23 y 28 de enero
    }

    @Test
    fun `dia normal no muestra badge`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 9),
                    selectedDate = LocalDate.of(2026, 9, 7),
                    config = fakeConfig(), isExpanded = false, onDayClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        // Setiembre: 14 y 28 sí tienen badge; el día 7 seleccionado, no.
        // Este test solo fija que el tag existe y el grid compone: conteo exacto abajo.
        assertTrue(payMarkers().size == 2)
    }
}
```

Nota: en setiembre el grid de 42 días (ago-31…oct-11) incluye 14 y 28 de setiembre → exactamente 2. Si el grid mostrara días de pago de meses vecinos (no ocurre en 2026: ago-31/oct días sin pago), el conteo avisaría.

- [ ] **Step 2: Rojo** — corre Pay UI: FAIL (`Unresolved reference` no; falla porque no hay nodos `pay_marker`: `fetchSemanticsNodes` lanza / size 0).

- [ ] **Step 3: Implementación** en `CalendarGrid.kt` (3 micro-cambios, nada más):
  1. Import: añade `import com.example.utils.PayDayConfig` (junto al de `CRHolidayConfig`, `:59`).
  2. `baseDays` (`:85-87`): añade el cuarto elemento. Cambia el `Triple` por data class privada al final del archivo:
     ```kotlin
     private data class DayCellData(
         val date: LocalDate,
         val isWork: Boolean,
         val holidayName: String?,
         val payInfo: String?
     )
     ```
     y el builder:
     ```kotlin
     List(42) { i ->
         val d = dates[i]
         DayCellData(d, isWorkList[i], CRHolidayConfig.getHolidayForDate(d), PayDayConfig.getPayInfo(d))
     }
     ```
     Actualiza la desestructuración (`:125`): `val (date, isWork, holidayName, payInfo) = baseDays[idx]` y el `key` (`:127`): `key(date, isWork, holidayName, payInfo, isSelected)`. Pasa `payInfo = payInfo` a la celda.
  3. Celda: añade param `payInfo: String?` (estable, no rompe skip) tras `holidayName: String?,`; dentro, junto a `hasHolidayDot` (`:164`): `val hasPayBadge = payInfo != null`; en `semantics` (`:171-175`) añade `(payInfo?.let { ", pago $it" } ?: "")` tras el feriado; y el badge dentro del `Box(cellMod)` ANTES del `Column`:
     ```kotlin
     if (hasPayBadge) {
         Text(
             text = "₡",
             fontSize = 8.sp,
             fontWeight = FontWeight.Bold,
             color = Color(0xFF0A5C36),
             modifier = Modifier
                 .align(Alignment.TopEnd)
                 .padding(top = 1.dp, end = 3.dp)
                 .testTag("pay_marker")
         )
     }
     ```
     `sp`, `FontWeight`, `testTag` ya importados (`:41`, `:44`, `:37`). El `Box(cellMod)` hoy usa `contentAlignment = Alignment.Center`: cámbialo a sin alineación por defecto y centra el `Column` con `Modifier.align(Alignment.Center)` (el Column ya es `fillMaxSize`, así que el cambio es neutro; el badge usa `align(TopEnd)`).

- [ ] **Step 4: Verde + commit**

Run: Pay UI. Expected: exit 0 (2 tests; suite parcial intacta).

```bash
git add app/src/main/java/com/example/ui/screens/CalendarGrid.kt app/src/test/java/com/example/ui/screens/PayMarkerTest.kt
git commit -m "feat: badge de pago en grid"
```

### Task 3: Tarjeta en detalle + fila en leyenda

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt`
- Modify: `app/src/main/java/com/example/ui/screens/CalendarLegend.kt`
- Modify: `app/src/test/java/com/example/ui/screens/PayMarkerTest.kt` (2 tests más)

- [ ] **Step 1: Tests en rojo** — añade a `PayMarkerTest.kt` (imports `onNodeWithText`, `onNodeWithTag`, `assertIsDisplayed` de `androidx.compose.ui.test`):

```kotlin
@Test
fun `detalle muestra tarjeta de pago`() {
    composeTestRule.setContent {
        MyApplicationTheme {
            DayDetailPanel(
                selectedDate = LocalDate.of(2026, 1, 13),
                config = fakeConfig(),
                onRequestClose = {}
            )
        }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pago de salario").assertIsDisplayed()
    composeTestRule.onNodeWithText("Activos · primera quincena").assertIsDisplayed()
}

@Test
fun `detalle sin pago no muestra tarjeta`() {
    composeTestRule.setContent {
        MyApplicationTheme {
            DayDetailPanel(
                selectedDate = LocalDate.of(2026, 9, 7),
                config = fakeConfig(),
                onRequestClose = {}
            )
        }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithTag("pay_card", useUnmergedTree = true).fetchSemanticsNodes().let {
        assertTrue(it.isEmpty())
    }
}
```

- [ ] **Step 2: Rojo** — textos `Pago de salario` no existen → FAIL.
- [ ] **Step 3: Tarjeta** en `DayDetailPanel.kt`: junto a `holidayName` (`:91`) añade `val payInfo = remember(selectedDate) { PayDayConfig.getPayInfo(selectedDate) }` + import; tras la tarjeta de feriado (`:208-242`, DESPUÉS de su llave de cierre) inserta espejo con `tertiaryContainer`/`onTertiaryContainer`, icono `Icons.Filled.Payments`, tag `pay_card`:
```kotlin
if (payInfo != null) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = RoundedCornerShape(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pay_card")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Payments,
                contentDescription = "Pago de salario",
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "Pago de salario",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = payInfo,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}
```
(`Icons.Filled.*` ya importado con wildcard `:24`; `payInfo` smart-cast a String dentro del `if`.)
- [ ] **Step 4: Leyenda** en `CalendarLegend.kt:80-83`: añade cuarta fila con dorado fijo (paleta fija como `ShiftPalette`, visible en ambos modos):
```kotlin
LegendItem(name = "Día de pago", color = Color(0xFFD4A017))
```
`Color` ya importado (`:34`). Si en teléfono angosto los 4 items se aprietan (SpaceAround), es aceptable: `labelSmall` + nombres cortos; NO reordenes ni cambies los 3 existentes.
- [ ] **Step 5: Verde + commit**

Run: Pay UI (4 tests) + suite parcial estabilidad. Expected: exit 0.

```bash
git add app/src/main/java/com/example/ui/screens/DayDetailPanel.kt app/src/main/java/com/example/ui/screens/CalendarLegend.kt app/src/test/java/com/example/ui/screens/PayMarkerTest.kt
git commit -m "feat: tarjeta de pago en detalle + leyenda"
```

### Task 4: Suite + dispositivo

- [ ] **Step 1**: suite completa verde (58 tests).
- [ ] **Step 2**: `installDebug` + verificación manual: enero 2026 muestra ₡ en 13/23/28; tap en 13 → tarjeta; swipe entre meses sin jank nuevo; modo oscuro legible (badge y tarjeta).
- [ ] **Step 3**: Si todo OK, fila 018 DONE. Sin push salvo indicación.

## Test plan

- Nuevos (9): `PayDayConfigTest` 4 + `PayDayConfigPerfTest` 1 + `PayMarkerTest` 4.
- Red existente: suite 49 (tags intactos; tag nuevo solo `pay_marker`/`pay_card`).
- Perf: bulk 42×20 < 2000ms (mismo umbral que feriados); `payInfo: String?` stable → skip intacto (verificable con el reporte del compilador si hay duda, sin commitear el flag).

## Done criteria

- [ ] Enero 2026: ₡ en 13/23/28; resto de meses según tabla; 2025/2027 sin marcas.
- [ ] Tarjeta en detalle + fila en leyenda; modo oscuro legible.
- [ ] Suite 58/58 verde; cero cambios en Room/`ShiftConfig`/`MainViewModel`/settings/tweens/tags viejos.
- [ ] Solo archivos in-scope; fila 018 DONE.

## STOP conditions

- Cualquier paso exige tocar `ShiftConfig.kt`/`AppDatabase.kt`/migraciones → para y reporta (la spec prohíbe DB; sería rediseño, no apaño).
- `PayDayConfigPerfTest` supera 2000ms → para y reporta (no optimices a ciegas: cita la medición).
- Un test viejo de estabilidad/marcadores falla → revierte el Task y reporta (no toques el test).
- El badge degrada el skip (sospecha) → genera el reporte del compilador como en plan 017 Task 0; si `payInfo` sale inestable o la celda deja de ser skippable → para y reporta.
- Tentación de RTR/RCC, multiaño, toggle, notificaciones, `*.kts`/`*.toml` → fuera de scope, para y reporta.
- Cambios visuales fuera de lo especado (colores de turno, tamaños de celda, duraciones) → revierte ese hunk.

## Maintenance notes

- 2027+: esta tabla NO sirve; cuando salga la oficial se añade `PAY_YEAR = 2027` + su `when` (o mapa por año) en plan propio. No "generalizar" aquí.
- Si MEP corrige alguna quincena, el cambio es un literal + su assert; nada más.
- Revisor: `grep -ri "pay" app/src/main --include=*.kt -l` debe listar SOLO `PayDayConfig.kt`, `CalendarGrid.kt`, `DayDetailPanel.kt`, `CalendarLegend.kt`. Cero `pay` en `data/`.
