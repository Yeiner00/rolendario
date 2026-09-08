# 015 — Fix navegación loca + paleta azul/amarilla fija + limpieza rastros eventos

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Eliminar la sensación de app web al entrar/salir de Ajustes (slides 400ms + 220ms + back del sistema que salta sub-pantallas + posible re-animación del pager), fijar paleta azul trabajo / amarillo libre con contraste verificado, y dejar cero rastros confusos de eventos sin resucitar la feature.

**Architecture:** NavHost y AnimatedContent interno pasan de slide a fade rápido (150ms, 0 si reduceMotion); `BackHandler` en Ajustes para que el gesto/botón del sistema retroceda primero dentro de Ajustes; ancla del pager estable vía `rememberSaveable` (String) + guardas anti-pelea; paleta solo en código (`ShiftPalette`, sin migración DB porque columnas de color ya se eliminaron en v6); limpieza de comentarios que mencionan eventos.

**Tech Stack:** Kotlin, Jetpack Compose Material3, Navigation-Compose, Room v6 (sin cambios), Robolectric + Compose Test.

---

> AUTORIZA tocar `app/src` SOLO en los archivos listados por tarea. STOP ante cualquier STOP: parar y reportar, no improvisar.

## STOP conditions (todas las tareas)

1. `:app:testDebugUnitTest` debe quedar verde tras cada tarea (38 pruebas actuales + nuevas). Si una prueba previa falla por tu cambio, revierte la tarea y reporta.
2. No renombrar tags existentes (`calendar_grid`, `month_pager`, `day_detail_panel`, `work_days_input`, `free_days_input`, `back_button`, `today_button`, `settings_button`, `day_panel_handle`, `holiday_marker`, ...). Solo añadir tags nuevos si el plan lo pide.
3. No tocar `*.kts`, `*.toml`, ni resucitar Retrofit/Moshi/OkHttp/Firebase, ni prometer/reintroducir vacaciones/eventos/sync-calendario/pagos/Gemini. Sin `fallbackToDestructiveMigration`, sin bump de versión Room (la paleta es solo código).
4. Excepción puntual a la convención `AGENTS.md` (tween 400ms en navegación): autorizada por el usuario para este fix — la nav pasa a fade 150ms. No extender el cambio a otras animaciones fuera del plan.
5. Si el contraste azul/amarillo no llega a 4.5:1, parar y reportar (no bajar el umbral, no improvisar otro color sin confirmación).
6. Si `DROP COLUMN`, recrear tablas `user_events`/`custom_pay_dates`, o tocar `AppDatabase` versión/migraciones parece necesario, parar — este plan es sin migración.

Comandos canon (con `JAVA_HOME`/`ANDROID_HOME` de `AGENTS.md`):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:assembleDebug
```

## Diagnóstico (evidencia, no hipótesis suelta)

- `app/src/main/java/com/example/MainActivity.kt:85-120`: `NavHost` con `slideOutOfContainer/slideIntoContainer tween(400)` en las 4 transiciones. Ese slide horizontal es la "animación de retroceder como página web". Viene de `af8d198` (migración a Navigation-Compose); antes ya había slide 400ms con `AnimatedContent`, así que no es regresión de un commit puntual sino decisión de diseño que el usuario rechaza.
- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt:82,126-140`: sub-navegación interna con `AnimatedContent slide 220ms` + `currentSubScreen by remember { ... }` (no saveable) + botón back interno que sí respeta sub-pantalla (`99-104`), pero el back del sistema/gesto llama directo a `onNavigateBack()` → `popBackStack()`. Resultado: desde una sub-pantalla, el gesto sale de Ajustes por completo en vez de volver a la lista, y se encadenan dos slides opuestos (interno 220ms + nav 400ms) que se perciben como "va y viene".
- `app/src/main/java/com/example/ui/screens/MainScreen.kt:83-108`: sincronía pager↔ViewModel con `anchorMonth = remember { currentMonth }` (sin key explícita, sin saveable) + doble `LaunchedEffect` (`settledPage → selectMonth`, `currentMonth → animateScrollToPage` con guarda parcial `isScrollInProgress`). Al volver de Ajustes la composición se recrea; si el estado restaurado del pager y `currentMonth` discrepan un frame, el segundo efecto anima y el primero re-emite mes → riesgo de re-animación visible. Es causa secundaria; la primaria es el punto anterior.
- Colores: `ShiftPalette.kt` actual es verde `0xFF1B5E20` + coral `0xFFFFAB91` (contraste 7.87/9.52, plan 014). El azul/amarillo nunca fue paleta fija: era la selección del usuario en el picker eliminado en `0f5988b` (`workColors` incluía Navy `0xFF0D47A1`, `freeColors` incluía `0xFFFFF176` Bright yellow y `0xFF90CAF9` Blue). Restaurar pickers sería revertir 014 + migración DB; lo acordado es paleta fija azul/amarillo.
- Eventos: eliminados a propósito en `0f5988b` (`DROP TABLE user_events` en `MIGRATION_3_4`, fuera FAB/diálogo/receiver/permisos). Solo queda un comentario en `CalendarGrid.kt:78` que mienta "Eventos/anotaciones" y confunde. No es bug, no se reintroduce.

---

### Task 1: Nav sin slides (fade rápido)

**Files:**
- Modify: `app/src/main/java/com/example/MainActivity.kt:68-128`
- Test: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt` (solo lectura en este task, sin cambios salvo que un test aserte slides — si lo hace, STOP y reporta en vez de renombrar)

- [ ] **Step 1: Verificar estado actual**

Run:
```powershell
Select-String -Path "app/src/main/java/com/example/MainActivity.kt" -Pattern "slideOutOfContainer|slideIntoContainer|tween\(400\)"
```
Expected: 4 ocurrencias (exit, popEnter, enter, popExit con `tween(400)`).

- [ ] **Step 2: Reemplazar los 4 transitions por fade 150ms (0 si reduceMotion)**

Código final esperado en `AppNavHost` (mantener firmas, solo cambia el cuerpo de las 4 lambdas):

```kotlin
composable(
    route = AppScreen.MAIN.route,
    exitTransition = {
        if (reduceMotion) fadeOut(animationSpec = tween(0))
        else fadeOut(animationSpec = tween(150))
    },
    popEnterTransition = {
        if (reduceMotion) fadeIn(animationSpec = tween(0))
        else fadeIn(animationSpec = tween(150))
    }
) {
    MainScreen(
        viewModel = mainViewModel,
        onNavigateToSettings = { navController.navigate(AppScreen.SETTINGS.route) }
    )
}
composable(
    route = AppScreen.SETTINGS.route,
    enterTransition = {
        if (reduceMotion) fadeIn(animationSpec = tween(0))
        else fadeIn(animationSpec = tween(150))
    },
    popExitTransition = {
        if (reduceMotion) fadeOut(animationSpec = tween(0))
        else fadeOut(animationSpec = tween(150))
    }
) {
    SettingsScreen(
        viewModel = mainViewModel,
        onNavigateBack = { navController.popBackStack() }
    )
}
```

Notas: borrar imports ya sin uso (`AnimatedContentTransitionScope`) solo si el archivo no los usa en otro lado; no tocar `startDestination`, `rememberNavController`, `MainViewModelFactory`, ni `reduceMotion`.

- [ ] **Step 3: Compilar**

Run: `.\gradlew.bat :app:compileDebugKotlin`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Suite**

Run: `.\gradlew.bat :app:testDebugUnitTest`
Expected: exit 0, 38+ pruebas en verde.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/MainActivity.kt
git commit -m "fix: nav sin slides tipo web, solo fade rapido"
```

### Task 2: Back del sistema respeta sub-pantallas + sin slide interno

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/SettingsScreen.kt:1-145`
- Test: crear `app/src/test/java/com/example/ui/screens/SettingsBackTest.kt`

- [ ] **Step 1: Escribir el test que falla (back interno + sin slide)**

```kotlin
package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsBackTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `entrar a subpantalla y volver con back interno regresa a la lista`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        app.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val vm = com.example.ui.viewmodel.MainViewModel(app)
        composeTestRule.setContent { MyApplicationTheme { SettingsScreen(viewModel = vm, onNavigateBack = {}) } }
        composeTestRule.waitForIdle()
        // Abre la primera tarjeta (rol). El tag exacto existe: config_card_shift_config.
        composeTestRule.onNodeWithTag("config_card_shift_config").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("work_days_input").assertExists()
        // Back interno vuelve a la lista sin salir de Ajustes.
        composeTestRule.onNodeWithTag("back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("config_card_shift_config").assertExists()
        assertTrue(true)
    }
}
```

- [ ] **Step 2: Correr y ver FAIL**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.SettingsBackTest"`
Expected: FAIL (clase no existe) o error de compilación. Si falla por tag inexistente distinto a `config_card_shift_config`, STOP y reporta (no renombrar tags).

- [ ] **Step 3: Implementación mínima en `SettingsScreen.kt`**

3a. Import (junto a los demás imports):
```kotlin
import androidx.activity.compose.BackHandler
```

3b. Estado saveable (reemplaza línea 82):
```kotlin
// Antes:
// var currentSubScreen by remember { mutableStateOf<SettingsSubCategory?>(null) }
// Después:
var currentSubScreen by rememberSaveable { mutableStateOf<SettingsSubCategory?>(null) }
```

3c. BackHandler justo antes del `Scaffold` (después de `val reducedMotion = ...`):
```kotlin
// El gesto/botón del sistema retrocede primero dentro de Ajustes.
BackHandler(enabled = currentSubScreen != null) {
    currentSubScreen = null
}
```

3d. `transitionSpec` sin slides (reemplaza bloque 128-140):
```kotlin
transitionSpec = {
    if (reducedMotion) {
        (fadeIn(animationSpec = tween(0))).togetherWith(fadeOut(animationSpec = tween(0)))
    } else {
        (fadeIn(animationSpec = tween(150))).togetherWith(fadeOut(animationSpec = tween(150)))
    }
},
```

No tocar validaciones, `selectableGroup`, `liveRegion`, tags de errores, ni lógica de guardado.

- [ ] **Step 4: Ver test en verde + suite completa**

Run:
```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.SettingsBackTest"
.\gradlew.bat :app:testDebugUnitTest
```
Expected: PASS en ambos; suite total verde.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/SettingsScreen.kt app/src/test/java/com/example/ui/screens/SettingsBackTest.kt
git commit -m "fix: back de ajustes respeta subpantalla y sin slide interno"
```

### Task 3: Ancla del pager estable (anti va-y-viene de meses)

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:83-108`
- Test: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt` (reusar `swipe left advances one month`, sin renombrar)

- [ ] **Step 1: Reemplazar ancla volátil por saveable + guarda anti-pelea**

Reemplaza:
```kotlin
val anchorMonth = remember { currentMonth }
```
por:
```kotlin
// Ancla estable ante recomposiciones y retornos de nav (YearMonth no es Saveable -> String ISO).
var anchorMonthString by rememberSaveable { mutableStateOf(currentMonth.toString()) }
val anchorMonth = remember(anchorMonthString) { YearMonth.parse(anchorMonthString) }
```

Y endurece el efecto ViewModel→Pager (reemplaza bloque `LaunchedEffect(currentMonth)`):
```kotlin
// ViewModel -> Pager (botones, selector, today): solo saltos programáticos.
LaunchedEffect(currentMonth) {
    if (pagerState.isScrollInProgress) return@LaunchedEffect
    if (pagerState.currentPage != pagerState.settledPage) return@LaunchedEffect
    val expected = monthForPage(anchorMonth, pagerState.settledPage)
    if (currentMonth != expected) {
        val target = (pagerState.settledPage + pagesBetween(expected, currentMonth))
            .coerceIn(0, TOTAL_MONTH_PAGES - 1)
        // Salto instantáneo para meses lejanos, animado solo para +-1 (fluido, sin stutter).
        if (kotlin.math.abs(target - pagerState.settledPage) <= 1) {
            pagerState.animateScrollToPage(target)
        } else {
            pagerState.scrollToPage(target)
        }
    }
}
```

No tocar el efecto `LaunchedEffect(pagerState.settledPage)`, ni `rememberPagerState`, ni `key = { page -> ... }`, ni `beyondViewportPageCount`.

- [ ] **Step 2: Compilar y correr estabilidad del pager**

Run:
```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest"
```
Expected: BUILD SUCCESSFUL y los 6 tests de estabilidad en verde (`swipe left advances one month` incluido).

- [ ] **Step 3: Suite completa**

Run: `.\gradlew.bat :app:testDebugUnitTest`
Expected: exit 0.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "fix: ancla de meses estable al volver de ajustes"
```

### Task 4: Paleta fija azul trabajo / amarillo libre

**Files:**
- Modify: `app/src/main/java/com/example/ui/theme/ShiftPalette.kt:3-7`
- Test: `app/src/test/java/com/example/ui/theme/ShiftPaletteTest.kt` (sin renombrar tests, solo cambian los valores que verifican si hace falta; los nombres se mantienen)

Valores acordados (del picker eliminado):
- Trabajo: Navy `0xFF0D47A1` con texto blanco `0xFFFFFFFF`
- Libre: Bright yellow `0xFFFFF176` con texto `0xFF1A1A1A`

- [ ] **Step 1: Cambiar solo las 4 constantes**

```kotlin
object ShiftPalette {
    const val WorkBgArgb = 0xFF0D47A1.toInt()
    const val FreeBgArgb = 0xFFFFF176.toInt()
    const val WorkTextArgb = 0xFFFFFFFF.toInt()
    const val FreeTextArgb = 0xFF1A1A1A.toInt()
```

Resto del archivo (`relativeLuminance`, `contrastRatio`) intacto. No tocar `Theme.kt`, `CalendarGrid.kt`, `CalendarLegend.kt`, `DayDetailPanel.kt` (ya consumen `ShiftPalette`, heredan el cambio).

- [ ] **Step 2: Verificar contraste (test existente hace de red)**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.theme.ShiftPaletteTest"`
Expected: PASS (ambos ≥ 4.5:1). Si FAIL, STOP y reporta con los ratios medidos — no improvisar otro hex.

- [ ] **Step 3: Chequeo visual de impacto (sin abrir emulador)**

Run:
```powershell
Select-String -Path "app/src/main/java/com/example/ui/screens/CalendarGrid.kt","app/src/main/java/com/example/ui/screens/CalendarLegend.kt","app/src/main/java/com/example/ui/screens/DayDetailPanel.kt" -Pattern "ShiftPalette"
```
Expected: al menos 3 coincidencias (grid, leyenda, panel consumen la paleta → el cambio se propaga solo).

- [ ] **Step 4: Suite completa**

Run: `.\gradlew.bat :app:testDebugUnitTest`
Expected: exit 0.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/example/ui/theme/ShiftPalette.kt
git commit -m "feat: paleta fija azul trabajo y amarillo libre"
```

### Task 5: Cero rastros confusos de eventos (sin resucitar feature)

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/CalendarGrid.kt:77-79`
- Verify: `app/src/main/java/com/example/data/database/AppDatabase.kt` (solo lectura)

- [ ] **Step 1: Confirmar que no hay tabla ni DAO de eventos que borrar**

Run:
```powershell
Select-String -Path "app/src/main/java/com/example/data/database/AppDatabase.kt" -Pattern "user_events|UserEvent|custom_pay_dates"
Get-ChildItem -Recurse -Path "app/src/main/java" -File | Select-String -Pattern "user_events|UserEventDao|CustomPayDate|EventReminderReceiver|POST_NOTIFICATIONS"
```
Expected: 1 coincidencia intencional en `MIGRATION_3_4` (`DROP TABLE IF EXISTS user_events` + `custom_pay_dates`) y cero archivos `UserEvent*`/`CustomPayDate*`/`EventReminderReceiver*`. Si aparece DAO/entidad/receiver real, STOP y reporta (sería resurrección parcial no autorizada).

- [ ] **Step 2: Reescribir el único comentario confuso (sin cambiar lógica)**

Reemplaza en `CalendarGrid.kt`:
```kotlin
// Antes:
// Base costosa (turno + feriado) solo depende de mes+config.
// Eventos/anotaciones NO la invalidan -> el swipe no recalcula Easter ni parses.
```
por:
```kotlin
// Base costosa (turno + feriado) solo depende de mes+config.
// El detalle del día NO la invalida -> el swipe no recalcula Easter ni parses.
```

`git diff` de este task debe mostrar solo esa línea de comentario.

- [ ] **Step 3: Suite + diff limpio**

Run:
```powershell
.\gradlew.bat :app:testDebugUnitTest
git diff --stat HEAD
```
Expected: suite verde; diff solo `CalendarGrid.kt` (1 línea comentario).

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/CalendarGrid.kt
git commit -m "chore: elimina rastro confuso de eventos en comentario"
```

## Verificación final

- [ ] `.\gradlew.bat :app:testDebugUnitTest` exit 0 (38 + 1 nuevo `SettingsBackTest` = 39).
- [ ] `.\gradlew.bat :app:compileDebugKotlin` verde.
- [ ] `.\gradlew.bat :app:assembleDebug` verde (APK instalable para prueba manual: entrar a Ajustes → entrar a sub-pantalla → gesto atrás vuelve a la lista → otro atrás sale con fade, sin slides; el mes no cambia solo; días en azul/amarillo).
- [ ] `git diff main --stat` solo toca: `MainActivity.kt`, `SettingsScreen.kt`, `MainScreen.kt`, `ShiftPalette.kt`, `CalendarGrid.kt` (comentario) + 1 test nuevo. Cero `*.kts`/`*.toml`, cero cambios Room, cero columnas.

## Done criteria

- [ ] Salir de Ajustes (botón y gesto) hace fade rápido, sin slide web, sin ir y venir de meses.
- [ ] Días de trabajo en azul Navy y libres en amarillo con contraste ≥ 4.5:1 verificado por `ShiftPaletteTest`.
- [ ] Sin rastro confuso de eventos y sin reintroducir tablas/DAOs/permisos retirados.
