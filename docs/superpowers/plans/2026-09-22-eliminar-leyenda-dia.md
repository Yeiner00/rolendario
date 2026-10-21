# Eliminar leyenda del panel de día Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Eliminar la leyenda "Hoy es el día X de Y…" del panel de detalle de día, manteniendo badge, feriados y pagos.

**Architecture:** El panel pasa a usar solo `ShiftCalculator.isWorkDay()`; se borran `ShiftDayStatus`, `calculateStatus` y el `Text` de `summary`. Grid (`calculateGridIsWork`) y tarjetas de feriado/pago no se tocan.

**Tech Stack:** Kotlin, Jetpack Compose, JUnit4. Spec: `docs/superpowers/specs/2026-09-22-eliminar-leyenda-dia-design.md`.

---

## File Structure

- Modify: `app/src/test/java/com/example/utils/ShiftCalculatorPerfTest.kt` — el test que compara con `calculateStatus` pasa a valores conocidos del ciclo + consistencia `calculateGridIsWork` vs `isWorkDay`.
- Modify: `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt:87-90` — `isWork` vía `isWorkDay()`; `:200-206` — borrar `Spacer` + `Text` de `summary`.
- Modify: `app/src/main/java/com/example/utils/ShiftCalculator.kt:8-13` y `:77-132` — eliminar `ShiftDayStatus` y `calculateStatus`.
- No cambian: `isWorkDay`, `calculateGridIsWork`, badge, feriado, pago.

Comandos Gradle (PowerShell, raíz del repo):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
```

---

### Task 1: Test sin dependencia de `calculateStatus`

**Files:**
- Modify: `app/src/test/java/com/example/utils/ShiftCalculatorPerfTest.kt`

- [ ] **Step 1: Reescribir el test de red completa**

Reemplazar el primer test completo por este (la config 8/8 WORK con ancla `2026-05-19` es el existing `config()`):

```kotlin
package com.example.utils

import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShiftCalculatorPerfTest {
    private fun config() = ShiftConfig(
        workDays = 8,
        freeDays = 8,
        referenceDate = "2026-05-19",
        referenceType = ReferenceType.WORK
    )

    @Test fun `isWorkDay follows 8x8 cycle from WORK anchor`() {
        val cfg = config()
        assertTrue(ShiftCalculator.isWorkDay(LocalDate.of(2026, 5, 19), cfg))
        assertTrue(ShiftCalculator.isWorkDay(LocalDate.of(2026, 5, 26), cfg))
        assertFalse(ShiftCalculator.isWorkDay(LocalDate.of(2026, 5, 27), cfg))
        assertFalse(ShiftCalculator.isWorkDay(LocalDate.of(2026, 6, 3), cfg))
        assertTrue(ShiftCalculator.isWorkDay(LocalDate.of(2026, 6, 4), cfg))
    }

    @Test fun `isWorkDay matches calculateGridIsWork for full grid`() {
        val cfg = config()
        val start = LocalDate.of(2026, 9, 1)
        val dates = List(42) { start.plusDays(it.toLong()) }
        val grid = ShiftCalculator.calculateGridIsWork(dates, cfg)
        dates.forEachIndexed { i, date ->
            assertEquals("mismatch on $date", grid[i], ShiftCalculator.isWorkDay(date, cfg))
        }
    }

    @Test fun `bulk grid status is consistent and fast`() {
        val cfg = config()
        val start = LocalDate.of(2026, 9, 1)
        val dates = List(42) { start.plusDays(it.toLong()) }
        val t0 = System.nanoTime()
        repeat(20) {
            val result = ShiftCalculator.calculateGridIsWork(dates, cfg)
            assertEquals(42, result.size)
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000
        assertTrue("bulk grid too slow: ${elapsedMs}ms", elapsedMs < 1000)
    }
}
```

- [ ] **Step 2: Ejecutar solo este test**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --tests "com.example.utils.ShiftCalculatorPerfTest" --console=plain
```

Expected: PASS (los 3 tests; aún no se borra `calculateStatus`).

- [ ] **Step 3: Commit del test**

```powershell
git add app/src/test/java/com/example/utils/ShiftCalculatorPerfTest.kt
git commit -m "test: ShiftCalculator sin dependencia de calculateStatus"
```

---

### Task 2: Panel sin leyenda

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt`

- [ ] **Step 1: Sustituir `rotaStatus` por `isWork` booleano**

En `DayDetailPanel.kt:87-90`, reemplazar:

```kotlin
    val rotaStatus = remember(selectedDate, config.workDays, config.freeDays, config.referenceDate, config.referenceType, config.workLabel, config.freeLabel) {
        ShiftCalculator.calculateStatus(selectedDate, config)
    }
    val isWork = rotaStatus.isWorkDay
```

por:

```kotlin
    val isWork = remember(selectedDate, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
        ShiftCalculator.isWorkDay(selectedDate, config)
    }
```

- [ ] **Step 2: Borrar el `Text` de la leyenda (y el `Spacer` que solo lo precedía)**

En `DayDetailPanel.kt:200-206`, eliminar:

```kotlin
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = rotaStatus.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
```

Tras el borrado, el `Column` del badge termina tras el `Row` del punto+label. No tocar las cards de feriado (`holidayName`) ni de pago (`payInfo`).

- [ ] **Step 3: Compilar**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

Expected: BUILD SUCCESSFUL (`calculateStatus` aún existe; solo se dejó de llamar).

- [ ] **Step 4: Commit del panel**

```powershell
git add app/src/main/java/com/example/ui/screens/DayDetailPanel.kt
git commit -m "fix/ui: quitar leyenda redundante del panel de dia"
```

---

### Task 3: Borrar `ShiftDayStatus` y `calculateStatus`

**Files:**
- Modify: `app/src/main/java/com/example/utils/ShiftCalculator.kt`

- [ ] **Step 1: Eliminar `data class ShiftDayStatus`**

Borrar las líneas 8-13 (clase completa):

```kotlin
data class ShiftDayStatus(
    val isWorkDay: Boolean,
    val indexInBlock: Int,
    val blockTotal: Int,
    val summary: String
)
```

- [ ] **Step 2: Eliminar `fun calculateStatus`**

Borrar desde `fun calculateStatus(...)` (línea 77) hasta su llave de cierre (línea 132), sin tocar `isWorkDay` ni `calculateGridIsWork`. El archivo debe quedar con: `ResolvedConfig`, caché `resolve`, `isWorkDay`, `calculateGridIsWork`.

- [ ] **Step 3: Compilar y suite completa**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"; .\gradlew.bat :app:compileDebugKotlin; if ($?) { .\gradlew.bat :app:testDebugUnitTest --console=plain }
```

Expected: BUILD SUCCESSFUL + tests PASS (suite del proyecto, 38 o más).

- [ ] **Step 4: Verificar que no queden referencias**

Run:

```powershell
rg "calculateStatus|ShiftDayStatus|rotaStatus" app/
```

Expected: sin matches en `app/`.

- [ ] **Step 5: Commit de la limpieza**

```powershell
git add app/src/main/java/com/example/utils/ShiftCalculator.kt
git commit -m "chore: eliminar calculateStatus y ShiftDayStatus sin usos"
```

---

### Task 4: Verificación final y push

**Files:** ninguna (solo comandos).

- [ ] **Step 1: Suite completa + compile**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"; .\gradlew.bat :app:testDebugUnitTest --console=plain; if ($?) { .\gradlew.bat :app:compileDebugKotlin --console=plain }
```

Expected: BUILD SUCCESSFUL en ambos.

- [ ] **Step 2: Estado git solo con lo esperado**

Run:

```powershell
git status
git log --oneline -5
```

Expected: commits de este plan; no arrastrar archivos ajenos al working tree (README, build.gradle.kts, etc. que ya estaban modificados antes de empezar).

- [ ] **Step 3: Push**

Run:

```powershell
git push
```

Expected: rama `main` actualizada en `origin`.

---

## Self-review

- **Spec coverage:** badge/feriado/pago intactos (Task 2 solo borra `Text`+`Spacer`); `calculateStatus`/`ShiftDayStatus` fuera (Task 3); test reescrito (Task 1); verificación spec (Task 4).
- **Placeholders:** ninguno; comandos y código exactos.
- **Type consistency:** panel llama `isWorkDay(date, config): Boolean`; test usa la misma firma; no quedan referencias a `summary`.
