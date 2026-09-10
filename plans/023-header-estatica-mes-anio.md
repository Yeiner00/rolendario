# Header estática mes/año Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Cabecera del TopAppBar con ancho fijo para mes y año para que el año no se mueva al cambiar de mes, y botón hoy siempre visible desactivado en gris en el mes actual.

**Architecture:** Solo layout en `MainScreen.kt` topBar: separar el `Text` único en dos `Box` de ancho fijo dentro del mismo clicable que abre el diálogo existente, y cambiar el `if` del botón hoy por `enabled`. Sin cambios de ViewModel, navegación ni diálogos.

**Tech Stack:** Kotlin, Jetpack Compose Material3, StateFlow/YearMonth existente, Robolectric + Compose UI Test (JUnit4).

---

> **Executor instructions**: Follow this plan step by step. Run every verification command and confirm the expected result before moving to the next step. If anything in the "STOP conditions" section occurs, stop and report — do not improvise. This plan AUTORIZA tocar `app/src` solo en los archivos listados abajo. No tocar `*.kts`, `*.toml`, ni otros archivos de `app/src`.
>
> **Drift check (run first)**: `git diff --stat HEAD -- app/src/main/java/com/example/ui/screens/MainScreen.kt app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt`
> If any in-scope file changed since this plan was written, compare the "Current state" excerpts against the live code before proceeding; on a mismatch, treat it as a STOP condition.

## STOP conditions

- El valor de `AnchoMes` no cabe "Septiembre" en `titleLarge Bold` (overflow o ellipsis visible en preview/test) y requeriría medir tipografía en runtime.
- `today_button` con `enabled=false` desaparece o colapsa a 0.dp (Material3 no debe colapsar; si colapsa, parar).
- La suite `:app:testDebugUnitTest` baja de 38 tests verdes por causa ajena a este cambio.
- El diálogo `MonthYearSelectorDialog` requiere cambios (este plan lo prohíbe: un solo diálogo sin modificar).

## Current state

`MainScreen.kt:147-196` — título con un solo `Text` y botón condicional:

```kotlin
Text(
    text = "${currentMonth.month.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { it.titlecase() }} ${currentMonth.year}",
    fontWeight = FontWeight.Bold,
    style = MaterialTheme.typography.titleLarge
)
Spacer(modifier = Modifier.width(4.dp))
Icon(imageVector = Icons.Filled.ArrowDropDown, ...)
}
// Sin animación: fadeIn/fadeOut competía con el swipe del pager.
if (currentMonth != YearMonth.now()) {
    Row {
        Spacer(modifier = Modifier.width(4.dp))
        IconButton(onClick = { viewModel.goToToday(); isDayPanelVisible = true },
            modifier = Modifier.testTag("today_button")) { ... }
    }
}
```

Spec: `docs/superpowers/specs/2026-09-08-header-estatica-mes-anio-design.md` (opción B aprobada).

## File Structure

- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:147-196` — topBar title: dos `Box` fijos + botón hoy con `enabled`. No nuevos imports (ya existen `layout.*`, `material3.*`, `testTag`, `TextOverflow`, `FontWeight`, `Role`, `semantics`).
- Create + Test: `app/src/test/java/com/example/ui/screens/HeaderStabilityTest.kt` — 2 tests Compose+Robelectric: botón hoy siempre presente con enabled correcto, y posición X del año idéntica entre Mayo y Septiembre.
- No se modifica: `MainViewModel.kt`, `MonthYearDialog.kt`, `CalendarGrid.kt`, `MonthPager.kt`, `*.kts`, `*.toml`.

Comandos Gradle (PowerShell, desde la raíz del repo):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.HeaderStabilityTest" --console=plain
```

---

### Task 1: Failing test de cabecera estable

**Files:**
- Create: `app/src/test/java/com/example/ui/screens/HeaderStabilityTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HeaderStabilityTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun setUpMain(): com.example.ui.viewmodel.MainViewModel {
        val application = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        val viewModel = com.example.ui.viewmodel.MainViewModel(application)
        composeTestRule.setContent {
            MyApplicationTheme { MainScreen(viewModel = viewModel, onNavigateToSettings = {}) }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            try { composeTestRule.onNodeWithTag("month_pager").fetchSemanticsNode(); true }
            catch (e: AssertionError) { false }
        }
        return viewModel
    }

    @Test
    fun `today button is always present disabled in current month enabled outside`() {
        val viewModel = setUpMain()
        composeTestRule.waitForIdle()
        // En mes actual: presente pero desactivado (gris estándar).
        composeTestRule.onNodeWithTag("today_button").assertIsDisplayed().assertIsNotEnabled()
        // Fuera del mes actual: habilitado.
        viewModel.selectMonth(YearMonth.now().minusMonths(2))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_button").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `year x position does not move between short and long month names`() {
        val viewModel = setUpMain()
        viewModel.selectMonth(YearMonth.of(2026, 5)) // Mayo (corto)
        composeTestRule.waitForIdle()
        val xMayo = composeTestRule.onNodeWithTag("header_year")
            .fetchSemanticsNode().boundsInRoot.left
        viewModel.selectMonth(YearMonth.of(2026, 9)) // Septiembre (largo)
        composeTestRule.waitForIdle()
        val xSep = composeTestRule.onNodeWithTag("header_year")
            .fetchSemanticsNode().boundsInRoot.left
        assertEquals(xMayo, xSep, 1f)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.HeaderStabilityTest" --console=plain
```

Expected: FAIL — `No node found with tag header_year / today_button not found when in current month` (el layout actual no tiene `header_year` y el botón no existe en mes actual).

- [ ] **Step 3: Commit failing test**

```bash
git add app/src/test/java/com/example/ui/screens/HeaderStabilityTest.kt
git commit -m "test: header estable failing test mes-anio y boton hoy"
```

---

### Task 2: Layout fijo mes + año y botón hoy con enabled

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt:147-196`
- Test: `app/src/test/java/com/example/ui/screens/HeaderStabilityTest.kt`

- [ ] **Step 1: Replace topBar title block with fixed boxes**

Replace this exact block in `MainScreen.kt:154-196`:

```kotlin
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Cambiar mes y año",
                                ) { showMonthSelectorDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .semantics { contentDescription = "Seleccionar mes y año actual" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${currentMonth.month.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { it.titlecase() }} ${currentMonth.year}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Seleccionar Mes/Año",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        // Sin animación: fadeIn/fadeOut competía con el swipe del pager.
                        if (currentMonth != YearMonth.now()) {
                            Row {
                                Spacer(modifier = Modifier.width(4.dp))
                                IconButton(
                                    onClick = {
                                        viewModel.goToToday()
                                        isDayPanelVisible = true
                                    },
                                    modifier = Modifier.testTag("today_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Today,
                                        contentDescription = "Volver al día de hoy",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
```

With:

```kotlin
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Cambiar mes y año",
                                ) { showMonthSelectorDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .semantics { contentDescription = "Seleccionar mes y año actual" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(136.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = currentMonth.month.getDisplayName(TextStyle.FULL, localeCR).replaceFirstChar { it.titlecase() },
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.testTag("header_month")
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.width(58.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = currentMonth.year.toString(),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier.testTag("header_year")
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = "Seleccionar Mes/Año",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        // Sin animación: fadeIn/fadeOut competía con el swipe del pager.
                        // Botón hoy siempre compuesto: enabled controla gris/vivo sin mover layout.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    viewModel.goToToday()
                                    isDayPanelVisible = true
                                },
                                enabled = currentMonth != YearMonth.now(),
                                modifier = Modifier.testTag("today_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Today,
                                    contentDescription = "Volver al día de hoy",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
```

Notes: `remember` keys sin cambios. Sin `animateContentSize`. `136.dp` cabe "Septiembre" en `titleLarge Bold` es-CR con margen; `58.dp` cabe "2026". Si "Septiembre" se recorta en algún display, es STOP (no reducir fuente, reportar).

- [ ] **Step 2: Run header tests to verify they pass**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.HeaderStabilityTest" --console=plain
```

Expected: BUILD SUCCESSFUL, 2 tests passed.

- [ ] **Step 3: Run full suite**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

Expected: BUILD SUCCESSFUL, 40 tests (38 previas + 2 nuevas), 0 failures.

- [ ] **Step 4: Compile debug Kotlin**

Run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:compileDebugKotlin --console=plain
```

Expected: BUILD SUCCESSFUL, sin warnings nuevos en `MainScreen.kt`.

- [ ] **Step 5: Commit implementation**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "feat: cabecera estatica mes-anio y boton hoy con enabled"
```

---

## Self-Review

1. Spec coverage: mes fijo (Box 136.dp + test X igual) sí; año fijo (Box 58.dp) sí; botón siempre gris/vivo (`enabled`, sin `if`) sí; un solo diálogo sin cambios sí; sin animación header sí; tags estables (`today_button` conservado, `header_month`/`header_year` nuevos sin renombrar) sí.
2. Placeholder scan: sin TBD/TODO; dp concretos (136/58/8/4); comandos exactos con expected; código completo de test e implementación; sin "similar a Task N".
3. Type consistency: `YearMonth.now()`, `selectMonth(YearMonth)`, `testTag`, `boundsInRoot.left: Float`, `assertEquals(Float, Float, Float)` consistentes entre Task 1 y Task 2.
