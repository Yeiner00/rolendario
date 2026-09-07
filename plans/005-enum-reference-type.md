# Plan 005: Enum ReferenceType en vez de String "WORK"/"FREE"

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/java/com/example/data/entity/ShiftConfig.kt app/src/main/java/com/example/utils/ShiftCalculator.kt app/src/main/java/com/example/ui/screens/SettingsScreen.kt app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P2
- **Effort**: S
- **Risk**: MED
- **Depends on**: plans/004-validacion-settings.md (misma zona; aplicar DESPUÉS de 004 o hacer rebase)
- **Category**: tech-debt
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

`"WORK"`/`"FREE"` como `String` libre se compara con `==` en `ShiftCalculator.kt:61,67,91`, se escribe desde `SettingsScreen.kt:306-322` y se persiste en Room + prefs. Un typo (`"Work"`, `"work"`) compila y corrompe el cálculo silenciosamente (cae al branch `else`). Un `enum` lo hace imposible y el compilador guía. Riesgo MED por tocar Room (TypeConverter) + prefs legacy.

## Current state

- `ShiftConfig.kt:12`: `val referenceType: String = "WORK", // "WORK" or "FREE"`.
- `ShiftCalculator.kt:61`: `return if (r.referenceType == "WORK") rem < r.work else rem >= r.free`; `:67`: `val isWorkRef = r.referenceType == "WORK"`; `:91`: `return if (config.referenceType == "WORK") {`.
- `SettingsScreen.kt:298-325`: dos filas `RadioButton(selected = referenceTypeInput == "WORK"/"FREE")` con `referenceTypeInput: String`.
- `MainViewModel.kt:63-75,94-122`: `saveShiftConfig(work, free, refDate, refType: String)`, prefs `quick_reference_type` String, `loadQuickShiftConfig` con `?: "WORK"`.
- Sin TypeConverters en el proyecto; Room persiste Strings por defecto. MinSdk 24, Kotlin 2.2.10.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope**:

- `app/src/main/java/com/example/data/entity/ShiftConfig.kt` (nuevo `enum class ReferenceType { WORK, FREE }` + campo tipado)
- `app/src/main/java/com/example/data/database/AppDatabase.kt` (TypeConverter WORK↔"WORK"; DB version NO cambia — el contenido almacenado sigue siendo el mismo String)
- `app/src/main/java/com/example/utils/ShiftCalculator.kt` (comparar contra enum)
- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` (estado tipado + radios)
- `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` (firmas + prefs con `valueOf` tolerante a legacy)
- Tests que referencien `"WORK"`/`"FREE"` como String (actualizar a `ReferenceType.WORK/FREE`)

**Out of scope** (NO tocar):

- Validación de rangos/fecha (plan 004 — ya aplicado; solo adaptar tipos)
- Eliminar columnas pay (plan 002) ni DI (plan 006)
- Cambiar el valor almacenado en DB/prefs (debe seguir `"WORK"`/`"FREE"` para no migrar)

## Git workflow

- Branch: `advisor/005-enum-reference-type`
- Commits: `refactor: tipa referenceType como enum con TypeConverter` (código) + `test: adapta tests a ReferenceType`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Crear enum + converter sin migrar datos

1. En `ShiftConfig.kt` (mismo archivo, arriba del entity):
```kotlin
enum class ReferenceType { WORK, FREE }
```
Cambia el campo a `val referenceType: ReferenceType = ReferenceType.WORK`.
2. En `AppDatabase.kt` añade clase `Converters` con `@TypeConverter fun fromRef(v: ReferenceType) = v.name` y `fun toRef(s: String?) = try { ReferenceType.valueOf(s ?: "WORK") } catch (e: Exception) { ReferenceType.WORK }` (tolerante a legacy corrupto: cae a WORK como hoy cae al branch else/WORK-ish). Anota la DB con `@TypeConverters(Converters::class)`. NO subas `version`.

**Verify**: `compileDebugKotlin` verde. Si Room pide migración por cambio de tipo → STOP (el almacenado debe seguir siendo TEXT idéntico).

### Step 2: Actualizar calculadora, ViewModel y Settings

1. `ShiftCalculator.kt`: `r.referenceType == "WORK"` → `r.referenceType == ReferenceType.WORK` (3 sitios: `:61`, `:67`, `:91`); `ResolvedConfig.referenceType: String` → `ReferenceType`. Importa `com.example.data.entity.ReferenceType`.
2. `MainViewModel.kt`: `saveShiftConfig(..., refType: ReferenceType)`; prefs: `putString("quick_reference_type", refType.name)` y lectura `try { ReferenceType.valueOf(stored) } catch { WORK }`. `saveLabels` sin cambios.
3. `SettingsScreen.kt`: `referenceTypeInput` pasa a `ReferenceType` (`remember(config) { mutableStateOf(config.referenceType) }`); radios comparan con `ReferenceType.WORK/FREE`; el validador del plan 004 (`validateReferenceType(String)`) se elimina o se adapta a enum (si 004 ya existe, actualiza `SettingsValidationTest` en consecuencia — el enum hace el validador innecesario; borrarlo es correcto).

**Verify**: `compileDebugKotlin` verde + `grep -rn '"WORK"\|"FREE"' app/src/main --include=*.kt` solo muestra el converter y defaults (cero comparaciones `== "WORK"`).

### Step 3: Actualizar tests y correr suite

Actualiza `MainViewModelSaveTest` (plan 001), `ShiftCalculatorPerfTest`, fakes de `MainScreenCalendarStabilityTest` a `ReferenceType.WORK/FREE`.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` → BUILD SUCCESSFUL.

## Test plan

- Sin tests nuevos obligatorios; se adaptan los existentes al enum.
- Añade UN assertion barato donde tenga sentido: `toRef("bogus") == WORK` (tolerancia legacy) en el test de migración o en un `ConvertersTest` nuevo de 5 líneas.
- Verificación: suite verde + grep del paso 2.

## Done criteria

- [ ] `testDebugUnitTest` exits 0
- [ ] Cero `== "WORK"` / `== "FREE"` fuera del converter
- [ ] DB `version` sin cambios y sin migración nueva (el almacenamiento sigue TEXT)
- [ ] Solo in-scope modificado; fila 005 DONE

## STOP conditions

- Room exige migración/autoMigration por el cambio de tipo → para (significa que el column affinity cambió; no improvises una migración aquí).
- El plan 004 no está aplicado y `SettingsScreen` difiere de los extractos (validadores ausentes/presentes) → para y pide rebase; no dupliques lógica.
- Prefs legacy con valor inesperado crashea `valueOf` fuera del try → para; el converter/lector debe ser total.

## Maintenance notes

- A partir de aquí, nuevos tipos de anclaje se añaden al enum (exhaustive `when` avisará en `ShiftCalculator`).
- Revisor: comprobar que ningún `String` de UI se persiste directo sin pasar por el enum y que el converter es total (nunca lanza).
- No mezclar con plan 006 (DI): ese plan consume este enum en firmas, no lo redefine.
