# 014 — Accesibilidad + limpieza de colores muertos — Plan de implementación

> **For agentic workers:** steps use checkbox (`- [ ]`) syntax for tracking.
> Ejecutar por fases en orden; cada fase termina con suite verde + commit.

**Goal:** aplicar el spec `docs/superpowers/specs/2026-09-08-rolendario-a11y-limpieza-db-design.md` en 5 fases testeables.

**Architecture:** paleta fija verificada primero; migración Room manual 5→6 antes de tocar la UI que la consume; semántica y movimiento con cambios mínimos y reversibles.

**Tech Stack:** Kotlin, Jetpack Compose Material3, Room, Robolectric + Compose Test.

---

> Autoriza tocar `app/src` SOLO en los archivos listados por fase. STOP ante
> cualquier STOP: parar y reportar, no improvisar.

## STOP conditions (todas las fases)

1. `:app:testDebugUnitTest` debe quedar en verde tras cada fase (38 pruebas
   actuales + nuevas). Si una prueba previa falla por tu cambio, revierte la
   fase y reporta.
2. No renombrar tags existentes (`calendar_grid`, `month_pager`,
   `day_detail_panel`, `work_days_input`, `free_days_input`, `back_button`,
   `today_button`, `settings_button`, `day_panel_handle`, ...). Solo añadir.
3. Fase 4: si `DROP COLUMN` falla en el entorno de test o la migración 5→6
   no preserva la fila, parar (mismo riesgo ya aceptado en la 4→5; no usar
   `fallbackToDestructiveMigration` jamás).
4. No tocar `*.kts`, `*.toml`, ni resucitar Retrofit/Moshi/OkHttp/Firebase,
   ni prometer vacaciones/eventos/sync/pagos/Gemini.

Comandos canon (con `JAVA_HOME`/`ANDROID_HOME` de `AGENTS.md`):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:assembleDebug
```

## Fase 1 — Paleta fija verificada (base de todo)

Archivos: crear `app/src/main/java/com/example/ui/theme/ShiftPalette.kt`,
crear `app/src/test/java/com/example/ui/theme/ShiftPaletteTest.kt`.
Contraste medido: trabajo `#1B5E20`+blanco = 7.87:1, libre `#FFAB91`+`#1A1A1A`
= 9.52:1 (mínimo 4.5:1 texto, 3:1 no-texto).

Paso 1 — test rojo. Crear `ShiftPaletteTest.kt`:

```kotlin
package com.example.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftPaletteTest {
    @Test
    fun `work text on work bg meets 4_5 to 1`() {
        assertTrue(ShiftPalette.contrastRatio(ShiftPalette.WorkBgArgb, ShiftPalette.WorkTextArgb) >= 4.5)
    }

    @Test
    fun `free text on free bg meets 4_5 to 1`() {
        assertTrue(ShiftPalette.contrastRatio(ShiftPalette.FreeBgArgb, ShiftPalette.FreeTextArgb) >= 4.5)
    }
}
```

Paso 2 — correr y ver FAIL (`ShiftPalette` no existe):

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.theme.ShiftPaletteTest"
```

Paso 3 — implementar `ShiftPalette.kt` (matemática pura, sin Compose para
que el test JVM no necesite Robolectric):

```kotlin
package com.example.ui.theme

object ShiftPalette {
    const val WorkBgArgb = 0xFF1B5E20.toInt()
    const val FreeBgArgb = 0xFFFFAB91.toInt()
    const val WorkTextArgb = 0xFFFFFFFF.toInt()
    const val FreeTextArgb = 0xFF1A1A1A.toInt()

    private fun linearize(c: Double): Double =
        if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)

    fun relativeLuminance(argb: Int): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }

    fun contrastRatio(argb1: Int, argb2: Int): Double {
        val (hi, lo) = listOf(relativeLuminance(argb1), relativeLuminance(argb2)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
```

Paso 4 — correr, esperado PASS (7.87 y 9.52).
Paso 5 — commit: `git add` de los 2 archivos +
`git commit -m "test: paleta fija con contraste verificado"`.

## Fase 2 — Feriado con forma + paleta en UI

Archivos: modificar `CalendarGrid.kt`, `CalendarLegend.kt`. Nada de DB.

Paso 1 — test rojo. Crear
`app/src/test/java/com/example/ui/screens/HolidayMarkerTest.kt`:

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
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HolidayMarkerTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `mayo muestra marcadores de feriado`() {
        val config = ShiftConfig(
            workDays = 8, freeDays = 8, referenceDate = "2026-05-19",
            referenceType = ReferenceType.WORK, workLabel = "Trabajo", freeLabel = "Libre"
        )
        composeTestRule.setContent {
            MyApplicationTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 5),
                    selectedDate = java.time.LocalDate.of(2026, 5, 1),
                    config = config, isExpanded = false, onDayClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        val markers = composeTestRule.onAllNodesWithTag("holiday_marker").fetchSemanticsNodes()
        assertTrue(markers.size >= 1) // 1.º de mayo: Día del Trabajo
    }
}
```

NOTA: este test solo compilará tras la Fase 4 (el constructor de
`ShiftConfig` aún tiene colores). Si ejecutas la Fase 2 antes que la 4, usa
el constructor actual con `workColorArgb`/`freeColorArgb` y quítalos en la
Fase 4. Orden recomendado: Fase 1 → Fase 4 → Fase 2 → Fase 3.

Paso 2 — correr, esperado FAIL (no existe el tag).
Paso 3 — en `CalendarGrid.kt`: `DotIndicator` pasa a marcador con borde
(misma forma que usará la leyenda) y la celda usa `ShiftPalette`:

```kotlin
val workBg = remember(ShiftPalette.WorkBgArgb) { Color(ShiftPalette.WorkBgArgb) }
val freeBg = remember(ShiftPalette.FreeBgArgb) { Color(ShiftPalette.FreeBgArgb) }
```

```kotlin
@Composable
private fun HolidayMarker() {
    Box(
        modifier = Modifier
            .size(6.dp)
            .testTag("holiday_marker")
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
            .border(1.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
    )
}
```

y en `CalendarDayCell` reemplazar `DotIndicator(...)` por `HolidayMarker()`
(borrar `DotIndicator`).

Paso 4 — en `CalendarLegend.kt`: `LegendItem` gana `ring: Boolean = false`
que aplica el mismo borde, y la entrada de feriado lo usa:

```kotlin
LegendItem(name = "Feriado", color = MaterialTheme.colorScheme.error, ring = true)
```

```kotlin
@Composable
fun LegendItem(name: String, color: Color, ring: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
                .then(if (ring) Modifier.border(1.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(2.dp)) else Modifier)
        )
        ...
    }
}
```

(`border` ya importado en ese archivo.)
Paso 5 — suite verde + commit `feat: marcador de feriado con forma`.
STOP: si el borde degrada el rendimiento del grid en tests de estabilidad,
quitar el `border` de la celda y dejar forma solo en leyenda + reportar.

## Fase 3 — Formularios anunciables

Archivo: modificar `SettingsScreen.kt`. Crear
`app/src/test/java/com/example/ui/screens/SettingsFormSemanticsTest.kt`.

Paso 1 — test rojo: abrir ajustes, entrar a `config_card_shift_config`,
vaciar `work_days_input` y escribir `0`, esperar tag `work_days_error`:

```kotlin
composeTestRule.onNodeWithTag("config_card_shift_config").performClick()
composeTestRule.waitForIdle()
composeTestRule.onNodeWithTag("work_days_input").performTextClearance()
composeTestRule.onNodeWithTag("work_days_input").performTextInput("0")
composeTestRule.waitForIdle()
composeTestRule.onNodeWithTag("work_days_error").assertIsDisplayed()
```

(construir `MainViewModel(application)` con prefs limpias como en
`MainScreenCalendarStabilityTest`, `setContent { SettingsScreen(viewModel, {}) }`,
imports `performClick`, `performTextClearance`, `performTextInput`,
`assertIsDisplayed`; runner Robolectric sdk 36).
Correr: FAIL (no existe el tag).

Paso 2 — cambios mínimos en `SettingsScreen.kt`:
1. Fila de radios: añadir `.selectableGroup()` al `Row` contenedor
   (import `androidx.compose.foundation.selection.selectableGroup`).
2. Cada `supportingText` de error y el `Text(dateError)` ganan tag + región
   viva, ej.:

```kotlin
supportingText = { if (workError != null) Text(workError, modifier = Modifier.testTag("work_days_error").semantics { liveRegion = LiveRegionMode.Polite }) }
```

(imports `testTag`, `semantics`, `liveRegion`, `LiveRegionMode`;
repetir para `free_days_error` y `reference_date_error`).
Paso 3 — suite verde + commit `feat: errores de ajustes anunciables`.
STOP: si la región viva interfiere con el foco del `DatePickerDialog`
(doble lectura), quitar `liveRegion`, dejar tags y reportar.

## Fase 4 — Limpieza DB v5→v6

Archivos: `ShiftConfig.kt`, `MainViewModel.kt`, `AppDatabase.kt`,
`DayDetailPanel.kt` (+ `CalendarGrid.kt`/`CalendarLegend.kt` si la Fase 2 no
los migró a paleta), tests `AppDatabaseMigrationTest.kt`,
`MainScreenCalendarStabilityTest.kt` (`fakeConfig()` sin colores).

Paso 1 — test rojo en `AppDatabaseMigrationTest.kt` (mismo patrón manual +
reflexión; la entidad v5 tiene: id, workDays, freeDays, referenceDate,
referenceType, workColorArgb, freeColorArgb, workLabel, freeLabel):

```kotlin
@Test
fun `migrate 5 to 6 drops color columns`() {
    val db = createInMemoryDb()
    db.execSQL(
        "CREATE TABLE IF NOT EXISTS shift_config (" +
            "id INTEGER NOT NULL PRIMARY KEY, " +
            "workDays INTEGER NOT NULL, " +
            "freeDays INTEGER NOT NULL, " +
            "referenceDate TEXT NOT NULL, " +
            "referenceType TEXT NOT NULL, " +
            "workColorArgb INTEGER NOT NULL, " +
            "freeColorArgb INTEGER NOT NULL, " +
            "workLabel TEXT NOT NULL DEFAULT 'Trabajo', " +
            "freeLabel TEXT NOT NULL DEFAULT 'Libre')",
    )
    db.execSQL(
        "INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, " +
            "workColorArgb, freeColorArgb, workLabel, freeLabel) " +
            "VALUES (1, 6, 4, '2026-01-05', 'FREE', 1, 2, 'Trabajo', 'Descanso')",
    )

    getMigration("MIGRATION_5_6").migrate(db)

    val pragma = db.query("PRAGMA table_info(shift_config)")
    val columns = mutableSetOf<String>()
    while (pragma.moveToNext()) {
        columns.add(pragma.getString(pragma.getColumnIndex("name")))
    }
    pragma.close()
    assertEquals(false, columns.contains("workColorArgb"))
    assertEquals(false, columns.contains("freeColorArgb"))
    assertTrue(columns.contains("workLabel"))

    val cursor = db.query("SELECT workDays, referenceDate, workLabel FROM shift_config WHERE id = 1")
    assertTrue(cursor.moveToFirst())
    assertEquals(6, cursor.getInt(0))
    assertEquals("2026-01-05", cursor.getString(1))
    assertEquals("Trabajo", cursor.getString(2))
    cursor.close()
    db.close()
}
```

Correr: FAIL (no existe `MIGRATION_5_6`; la reflexión lanza).
Paso 2 — implementación:
- `ShiftConfig.kt`: borrar `workColorArgb`/`freeColorArgb`.
- `MainViewModel.kt`: borrar `KEY_WORK_COLOR`/`KEY_FREE_COLOR` y sus 4
  líneas en `loadQuickShiftConfig`/`cacheQuickShiftConfig` (valores viejos en
  prefs se ignoran, no se limpian — YAGNI).
- `AppDatabase.kt`: `version = 6`, añadir `MIGRATION_5_6` al
  `addMigrations(...)`:

```kotlin
private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE shift_config DROP COLUMN workColorArgb")
        db.execSQL("ALTER TABLE shift_config DROP COLUMN freeColorArgb")
    }
}
```

- `DayDetailPanel.kt` (y grid/leyenda si falta): `Color(config.workColorArgb)`
  → `Color(ShiftPalette.WorkBgArgb)` (igual en libre).
- `MainScreenCalendarStabilityTest.kt`: `fakeConfig()` sin colores.
- Opcional en el mismo commit de test: corregir el comentario obsoleto del
  test que dice `exportSchema=false` (el código usa `true` y existe
  `app/schemas/.../5.json`).
Paso 3 — `:app:testDebugUnitTest` verde,
`:app:compileDebugKotlin` (genera `app/schemas/.../6.json`; verificar que no
contiene las columnas con
`Select-String -Path "app/schemas/com.example.data.database.AppDatabase/6.json" -Pattern "ColorArgb"`
sin resultados), `:app:assembleDebug`.
Paso 4 — commits: `test: migracion 5 a 6 sin columnas de color` y
`feat: elimina colores configurables muertos` (+ `chore: esquema Room v6` si
el `6.json` lo requiere).
STOP: si `DROP COLUMN` falla o se pierde la fila, parar y reportar.

## Fase 5 — Respetar animaciones desactivadas

Archivos: crear `app/src/main/java/com/example/ui/anim/Motion.kt`, modificar
`MainScreen.kt`, `SettingsScreen.kt`. Crear
`app/src/test/java/com/example/ui/anim/MotionTest.kt`.

Paso 1 — test rojo. Crear `MotionTest.kt`:

```kotlin
package com.example.ui.anim

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MotionTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `detecta animaciones desactivadas del sistema`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        Settings.Global.putString(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, "0")
        var flag: Boolean? = null
        composeTestRule.setContent { flag = rememberReducedMotion() }
        composeTestRule.waitForIdle()
        assertTrue(flag == true)
        Settings.Global.putString(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, "1")
    }
}
```

Paso 2 — correr, esperado FAIL (no existe `rememberReducedMotion`).
Paso 3 — crear `Motion.kt`:

```kotlin
package com.example.ui.anim

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }
}
```

Paso 4 — usos. En `MainScreen.kt`:

```kotlin
val reducedMotion = rememberReducedMotion()
val panelDragState = remember(density, reducedMotion) {
    AnchoredDraggableState(
        ...
        snapAnimationSpec = if (reducedMotion) tween(durationMillis = 0) else tween(durationMillis = 150),
        ...
    )
}
```

(solo cambia la key del `remember` y el `snapAnimationSpec`; el resto igual).
En `SettingsScreen.kt`, al inicio del contenido añadir
`val reducedMotion = rememberReducedMotion()` (key explícita no necesaria:
sin keys no hay `remember` sin keys — es lectura directa en composición, vale)
y el `transitionSpec` pasa a:

```kotlin
transitionSpec = {
    if (reducedMotion) {
        (fadeIn(animationSpec = tween(0))).togetherWith(fadeOut(animationSpec = tween(0)))
    } else if (targetState != null) {
        (slideInHorizontally { width -> width } + fadeIn(animationSpec = tween(220)))
            .togetherWith(slideOutHorizontally { width -> -width } + fadeOut(animationSpec = tween(220)))
    } else {
        (slideInHorizontally { width -> -width } + fadeIn(animationSpec = tween(220)))
            .togetherWith(slideOutHorizontally { width -> width } + fadeOut(animationSpec = tween(220)))
    }
},
```

Paso 5 — suite verde + commit `feat: respeta animaciones desactivadas`.
STOP: si leer el ajuste rompe tests del pager o exige hilo nuevo, revertir
usos, dejar `Motion.kt` + test y reportar.

## Orden de ejecución

Fase 1 → Fase 4 → Fase 2 → Fase 3 → Fase 5 (la 2 depende de la firma final de
`ShiftConfig`; 3 y 5 son independientes y pueden adelantarse).
