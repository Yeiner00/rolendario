# Plan 004: Validar entradas de Settings (días, fecha, tipo)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/java/com/example/ui/screens/SettingsScreen.kt app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt app/src/main/java/com/example/utils/ShiftCalculator.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: S
- **Risk**: LOW
- **Depends on**: none (coordínese con plan 005, que toca los mismos archivos)
- **Category**: bug
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

Hoy un usuario puede escribir `0`, `-3`, `99999` o `abc` en días, o una fecha inválida, y la app lo "acepta": `toIntOrNull() ?: 8` (`SettingsScreen.kt:333-334`) convierte basura en `8` silencioso, `ShiftCalculator` hace `coerceAtLeast(1)` y `catch (e: Exception) { LocalDate.of(2026,5,19) }` (`ShiftCalculator.kt:35-41`). El calendario muestra un rol que el usuario no pidió, sin ningún error visible. Validar con mensajes inline elimina corrupción silenciosa.

## Current state

- `SettingsScreen.kt:226-243` dos `OutlinedTextField` numéricos sin validador; `:331-348` botón Guardar:
```kotlin
val workCount = workDaysInput.toIntOrNull() ?: 8
val freeCount = freeDaysInput.toIntOrNull() ?: 8
viewModel.saveShiftConfig(work = workCount, free = freeCount, refDate = referenceDateInput, refType = referenceTypeInput)
scope.launch { snackbarHostState.showSnackbar("Configuración del rol guardada") }
```
Sin rango, sin validación de fecha (`referenceDateInput` pasa crudo; el DatePicker lo escribe bien pero el estado inicial viene de `config.referenceDate` que podría ser legacy corrupto).
- `ShiftCalculator.kt:29-53` `resolve()` con fallback silencioso y `coerceAtLeast(1)`. NO cambiar su comportamiento en este plan (solo dejar de depender de él como validador).
- `MainViewModel.kt:63-75` `saveShiftConfig` no valida; valida la UI en este plan (no el ViewModel — el VM se endurece en plan 006).
- Convención UI: `OutlinedTextField(singleLine=true)`, `testTag("work_days_input"/"free_days_input")`, `SnackbarHost` para confirmaciones, `Role.RadioButton` para tipo.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope**:

- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` (validadores + errores inline + gating del botón)
- `app/src/test/java/com/example/ui/screens/SettingsValidationTest.kt` (crear; test puro de las funciones de validación)

**Out of scope** (NO tocar):

- `ShiftCalculator.kt` — no cambiar fallback/coerce aquí (plan 006 decide si hacerlo estricto)
- `MainViewModel.kt`, `ShiftConfig.kt`, `AppDatabase.kt`
- Cambiar el enum/tipo de `referenceType` (plan 005); aquí se valida el `String` existente contra `{"WORK","FREE"}`
- Strings de error: hardcodear en español como el resto de la pantalla (no introducir i18n en este plan)

## Git workflow

- Branch: `advisor/004-validacion-settings`
- Commit: `fix: valida entradas de rol en Settings con errores inline`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Extraer funciones puras de validación (testeables)

Al final de `SettingsScreen.kt` (nivel archivo, `internal` para testear) añade:

```kotlin
internal fun validateDayCount(input: String, fieldName: String, min: Int = 1, max: Int = 31): String? {
    val v = input.trim().toIntOrNull() ?: return "$fieldName debe ser un número entre $min y $max"
    return if (v in min..max) null else "$fieldName debe estar entre $min y $max"
}
internal fun validateReferenceDate(input: String): String? {
    return try { java.time.LocalDate.parse(input.trim()); null }
    catch (e: Exception) { "Fecha inválida (usa el selector de fecha)" }
}
internal fun validateReferenceType(input: String): String? =
    if (input == "WORK" || input == "FREE") null else "Tipo inválido"
```

Rango `1..31`: un ciclo mayor a 31 días no tiene sentido para turnos rotativos CR y evita grids degenerados; documenta la elección en un comentario. Si el mantenedor quiere otro rango, es un cambio de una constante.

**Verify**: `compileDebugKotlin` verde.

### Step 2: Cablear errores inline y gating

1. En el composable, calcula `val workError = remember(workDaysInput) { validateDayCount(workDaysInput, "Días trabajados") }` (análogo free + date + type).
2. Pasa `isError = workError != null` y `supportingText = { workError?.let { Text(it) } }` a cada `OutlinedTextField`. Para la fila de fecha, muestra el error bajo el selector (un `Text` rojo `MaterialTheme.colorScheme.error` solo si `dateError != null`).
3. Botón "Guardar Cambios de Rol": `enabled = listOf(workError, freeError, dateError, typeError).all { it == null }`. Al hacer click (ya solo posible si válido) parsea con `toInt()` directo (sin `?: 8`) y guarda. Mantén el snackbar de éxito y el `currentSubScreen = null`.
4. NO cambies `remember(config)` de los inputs (eso es plan 006 si hace falta); solo añade validación.

**Verify**: `compileDebugKotlin` verde; inspección manual: con `workDaysInput="0"` el botón se deshabilita y aparece el mensaje.

### Step 3: Tests puros de validación

Crea `app/src/test/java/com/example/ui/screens/SettingsValidationTest.kt` (JUnit puro, sin Robolectric):

- `day count accepts 1..31, rejects 0/negatives/abc/empty/32+`
- `reference date accepts 2026-05-19, rejects ""/"19-05-2026"/"2026-13-01"`
- `reference type accepts WORK/FREE, rejects work/""/null-ish`

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.SettingsValidationTest"` → pass; luego suite completa verde.

## Test plan

- Nuevos: `SettingsValidationTest` (≥3 tests).
- Patrón: JUnit puro como `MonthPagerTest.kt` / `DayPanelAnchorsTest.kt` (sin Robolectric).
- Verificación: comandos de la tabla; además `grep -n "toIntOrNull() ?: 8" app/src/main/java/com/example/ui/screens/SettingsScreen.kt` → vacío.

## Done criteria

- [ ] `testDebugUnitTest` exits 0 con `SettingsValidationTest` en verde
- [ ] Entrada `0`/`abc`/fecha mala deshabilita Guardar y muestra error inline (verificable por tag existente + nuevo `testTag("work_days_error")` si lo añades — si lo añades, documéntalo aquí)
- [ ] Sin `?: 8` silencioso en el handler de Guardar
- [ ] Solo archivos in-scope modificados; `plans/README.md` fila 004 DONE

## STOP conditions

- El plan 005 ya cambió `referenceType` a enum y `validateReferenceType(String)` no encaja → para y reporta; ambos planes tocan el mismo bloque (necesitan rebase, no improvisación).
- `supportingText` no existe en la versión de Material3 del BOM 2024.09.00 (debería existir; si no compila, usa un `Text` bajo el campo) — si requiere rediseño mayor, para y reporta.
- La suite completa falla en tests preexistentes dos veces → para.

## Maintenance notes

- Si el rango `1..31` resulta restrictivo para algún rol real, subir `max` es un cambio de constante + test; no tocar `ShiftCalculator.coerceAtLeast`.
- Revisor: comprobar que el botón deshabilitado es el ÚNICO camino de guardado (no hay otro caller de `saveShiftConfig` sin validar) y que los mensajes están en español consistente.
- Seguimiento: plan 006 puede mover esta validación al ViewModel/dominio; la UI la conserva como primera barrera.
