# Botón "Hoy" Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Agregar un chip "Hoy" en el TopAppBar que salta al mes actual y selecciona el día de hoy.

**Architecture:** Una función atómica `goToToday()` en el ViewModel (una sola recomposición) + chip condicional en el título del TopAppBar. Sin cambios de navegación, temas ni persistencia.

**Tech Stack:** Kotlin, Jetpack Compose Material3, StateFlow, Robolectric + JUnit4 para el unit test.

---

## File Structure

- Modify: `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` — agregar `goToToday()` junto a `selectMonth()` (línea ~101).
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt` — chip en el slot `title` del TopAppBar (~líneas 114-134). Todo lo necesario ya está importado (`material3.*`, `animation.*`, `testTag`, `semantics`, `YearMonth`); solo agregar `AssistChip` vía wildcard existente (no requiere import nuevo).
- Create + Test: `app/src/test/java/com/example/ui/viewmodel/MainViewModelTest.kt` — test Robolectric del ViewModel real (sigue el patrón de `app/src/test/java/com/example/ExampleRobolectricTest.kt`).
- No se agrega test de UI Compose para el chip (YAGNI): `MainScreen` exige un `MainViewModel` real y el chip queda cubierto por `testTag("today_button")` + verificación manual. La lógica (qué hace el tap) vive en `goToToday()` y sí se testea.

Comandos Gradle (PowerShell, desde la raíz del repo; Java viene del JBR de Android Studio):

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; $env:ANDROID_HOME=$env:LOCALAPPDATA+'\Android\Sdk'; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; $env:PATH=$env:JAVA_HOME+'\bin;'+$env:PATH
```

---

### Task 1: Failing test para `goToToday()`

**Files:**
- Create: `app/src/test/java/com/example/ui/viewmodel/MainViewModelTest.kt`

- [ ] **Step 1: Write the failing test**

```kotlin
package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainViewModelTest {

    private fun createViewModel(): MainViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return MainViewModel(context.applicationContext as Application)
    }

    @Test
    fun `goToToday sets current month and selected date to today`() {
        val viewModel = createViewModel()
        val pastMonth = YearMonth.now().minusMonths(3)
        viewModel.selectMonth(pastMonth)
        viewModel.selectDate(pastMonth.atDay(5))

        viewModel.goToToday()

        assertEquals(YearMonth.now(), viewModel.currentMonth.value)
        assertEquals(LocalDate.now(), viewModel.selectedDate.value)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.viewmodel.MainViewModelTest" --console=plain
```

Expected: FAIL con `Unresolved reference 'goToToday'`.

---

### Task 2: Implementar `goToToday()` en el ViewModel

**Files:**
- Modify: `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` (después de `selectMonth`, línea ~101-103)
- Test: `app/src/test/java/com/example/ui/viewmodel/MainViewModelTest.kt`

- [ ] **Step 1: Add `goToToday()` after `selectMonth`**

```kotlin
    fun selectMonth(yearMonth: YearMonth) {
        _currentMonth.value = yearMonth
    }

    fun goToToday() {
        _currentMonth.value = YearMonth.now()
        _selectedDate.value = LocalDate.now()
    }
```

(`YearMonth` y `LocalDate` ya están importados en ese archivo.)

- [ ] **Step 2: Run the test to verify it passes**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.viewmodel.MainViewModelTest" --console=plain
```

Expected: PASS (1 test). El `init` del ViewModel toca Room bajo Robolectric; Room 2.7 + Robolectric 4.16 lo soportan. Si el `init` fallara por la DB, no reestructurar producción: reportar el error exacto y parar.

- [ ] **Step 3: Commit**

```bash
git add app/src/test/java/com/example/ui/viewmodel/MainViewModelTest.kt app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt
git commit -m "feat: add goToToday to MainViewModel with unit test"
```

---

### Task 3: Chip "Hoy" en el TopAppBar

**Files:**
- Modify: `app/src/main/java/com/example/ui/screens/MainScreen.kt` (slot `title` del TopAppBar, bloque que empieza en `title = {` ~línea 114)

Contexto existente que se reutiliza sin cambios: `val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()`, `var isDayPanelVisible by rememberSaveable`, el `Row` clicable del título que abre el selector de mes.

- [ ] **Step 1: Wrap title row and add the conditional chip**

Reemplazar el `Row` del título por un `Row` contenedor con el `Row` clicable original intacto + chip condicional después de él:

```kotlin
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                        AnimatedVisibility(
                            visible = currentMonth != YearMonth.now(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Row {
                                Spacer(modifier = Modifier.width(8.dp))
                                AssistChip(
                                    onClick = {
                                        viewModel.goToToday()
                                        isDayPanelVisible = true
                                    },
                                    label = { Text("Hoy") },
                                    modifier = Modifier
                                        .testTag("today_button")
                                        .semantics { contentDescription = "Volver al día de hoy" }
                                )
                            }
                        }
                    }
                },
```

Notas: el chip va FUERA del `Row` clicable del título (evita clickables anidados). `AssistChip`, `AnimatedVisibility`, `fadeIn`/`fadeOut`, `testTag`, `semantics` y `YearMonth` ya están importados en este archivo. No agregar imports.

- [ ] **Step 2: Run full unit tests and debug build**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Expected: `BUILD SUCCESSFUL`, 8/8 tests PASS (7 existentes + 1 nuevo), sin warnings nuevos salvo el NPE cosmético de KSP ya conocido.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/example/ui/screens/MainScreen.kt
git commit -m "feat: add conditional Hoy chip to TopAppBar"
```

---

## Verificación manual en dispositivo (post-plan, fuera del plan)

1. Navegar a otro mes → el chip "Hoy" aparece junto al título.
2. Tocar "Hoy" → vuelve al mes actual, selecciona hoy y abre su detalle.
3. En el mes actual → el chip no se muestra.
4. Instalar con `adb install -r app\build\outputs\apk\debug\app-debug.apk`.
