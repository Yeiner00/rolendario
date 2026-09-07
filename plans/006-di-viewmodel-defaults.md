# Plan 006: DI ligera y defaults únicos en MainViewModel

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt app/src/main/java/com/example/data/repository/ShiftRepository.kt app/src/main/java/com/example/data/entity/ShiftConfig.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P2
- **Effort**: M
- **Risk**: MED
- **Depends on**: plans/001-tests-base-migracion-viewmodel.md, plans/005-enum-reference-type.md
- **Category**: tech-debt
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

`MainViewModel` construye `SharedPreferences` + `AppDatabase.getDatabase()` + `ShiftRepository` dentro del constructor (`MainViewModel.kt:16-21`), duplica defaults en 3 sitios (entity, `loadQuickShiftConfig`, `?: 8`/`"2026-05-19"`), y `saveShiftConfig` lee `shiftConfig.value` de un `stateIn(WhileSubscribed(5000))` que puede estar stale si nadie colecta (`:31-33`, `:63-75`). Resultado: imposible testear sin DB real y riesgo de overwrite con valores iniciales. Inyectar el repository + factory centraliza defaults sin introducir Hilt (overkill para una app de una tabla).

## Current state

```kotlin
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("turnosync_prefs", Context.MODE_PRIVATE)
    private val db = AppDatabase.getDatabase(application)
    private val repository = ShiftRepository(db.shiftConfigDao())
    private val initialShiftConfig = loadInitialShiftConfig()
    val shiftConfig: StateFlow<ShiftConfig> = repository.shiftConfig
        .map { it?.also(::cacheQuickShiftConfig) ?: initialShiftConfig }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initialShiftConfig)
    fun saveShiftConfig(work: Int, free: Int, refDate: String, refType: String) {
        viewModelScope.launch {
            val current = shiftConfig.value // ← puede ser initial stale
            saveConfig(current.copy(workDays = work, ...))
        }
    }
```
Defaults duplicados: `ShiftConfig()` (8/8/`2026-05-19`/WORK…), `loadQuickShiftConfig()` (`MainViewModel.kt:94-105` repite los mismos literales + colores + labels), `SettingsScreen.kt:333` (`?: 8`). Claves prefs duplicadas 8× (`quick_work_days`…).
- Tests actuales instancian `MainViewModel(application)` directo (`MainViewModelTest.kt:18-21`); deberán seguir compilando vía constructor por defecto (factory delega).
- Tras plan 005, `refType` ya es `ReferenceType` — este plan consume ese tipo, no lo redefine.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Tests VM+DB | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.viewmodel.*" --tests "com.example.data.*"` | exit 0 |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope**:

- `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` (constructor inyectable + companion defaults + save contra repository, no contra `shiftConfig.value`)
- `app/src/main/java/com/example/data/repository/ShiftRepository.kt` (añadir `firstConfigOrDefault()` suspendida si hace falta para el save)
- `app/src/main/java/com/example/data/entity/ShiftConfig.kt` (companion `DEFAULT` si se centraliza aquí; o en ViewModel — elegir UNO y documentarlo)
- `app/src/main/java/com/example/MainActivity.kt` (único call-site: proveer `Factory` con `viewModel(factory=...)`)
- Tests VM del plan 001 (adaptar al nuevo constructor)

**Out of scope** (NO tocar):

- Introducir Hilt/Koin — prohibido en este plan (DI manual con Factory basta)
- Cambiar esquema Room, validación UI (plan 004), enum (plan 005), split de MainScreen (plan 007)
- `SettingsScreen.kt` salvo imports si cambia una firma consumida

## Git workflow

- Branch: `advisor/006-di-viewmodel-defaults`
- Commits: `refactor: inyecta repository en MainViewModel y centraliza defaults` + `test: adapta tests de ViewModel a constructor inyectable`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Centralizar DEFAULT y constructor inyectable

1. Añade `companion object { val DEFAULT = ShiftConfig() }` en `ShiftConfig.kt` (o `MainViewModel.DEFAULT` — elige entidad; justifícalo en el commit: la entidad es la única fuente de defaults). Sustituye TODOS los literales duplicados (`8`, `"2026-05-19"`, `"WORK"`, colores, labels) por `DEFAULT.copy(...)`.
2. Cambia el constructor a:
```kotlin
class MainViewModel(
    application: Application,
    private val repository: ShiftRepository,
    private val prefs: SharedPreferences
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application,
        ShiftRepository(AppDatabase.getDatabase(application).shiftConfigDao()),
        application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )
    companion object { const val PREFS_NAME = "turnosync_prefs"; /* claves como consts */ }
```
Mantén el constructor secundario para no romper `MainActivity` ni tests existentes. Extrae las 8 claves a `const val`.

**Verify**: `compileDebugKotlin` verde; `grep -rn "turnosync_prefs\|quick_work_days" app/src/main --include=*.kt` muestra SOLO el companion (definiciones), no literales sueltos.

### Step 2: Eliminar la lectura stale en save

Cambia `saveShiftConfig`/`saveLabels` para leer la fuente de verdad, no el StateFlow tibio:
```kotlin
fun saveShiftConfig(...) = viewModelScope.launch {
    val base = repository.firstConfigOrDefault() // nueva suspendida: shiftConfig.first() ?: ShiftConfig.DEFAULT
    saveConfig(base.copy(...))
}
```
Añade `suspend fun firstConfigOrDefault(): ShiftConfig` a `ShiftRepository` implementada como `shiftConfig.first() ?: ShiftConfig.DEFAULT` (+ `checkAndPrepopulate` antes si procede). Mantén `cacheQuickShiftConfig` en `saveConfig` como hoy.

**Verify**: tests VM del plan 001 siguen verdes (adaptar construcción si usan el primario con fakes; si usan el secundario con app real, siguen válidos).

### Step 3: Cablear Factory en MainActivity

En `MainActivity.kt:39` cambia `viewModel()` por un `Factory` que delegue al secundario (o al primario con app). Lo más simple que preserva el scope activity:
```kotlin
val mainViewModel: MainViewModel = viewModel(factory = object : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(c: Class<T>): T = MainViewModel(app) as T
})
```
No cambies `AppNavHost` ni navegación.

**Verify**: suite completa verde.

## Test plan

- Reutiliza `MainViewModelSaveTest` (plan 001): añade caso `concurrent saves don't clobber` (guarda config y luego labels; assert ambos persisten) — este es EL test que prueba el fix del stale read.
- Patrón: constructor secundario en tests existentes (sin cambios); el caso nuevo puede usar el primario con repository real + prefs reales aisladas (`deleteDatabase` + clear prefs en `@Before`).
- Verificación: VM+DB tests verdes + suite verde.

## Done criteria

- [ ] `testDebugUnitTest` exits 0 con el caso concurrente en verde
- [ ] Cero literales de defaults fuera de `ShiftConfig.DEFAULT`; claves prefs como consts
- [ ] `saveShiftConfig`/`saveLabels` no leen `shiftConfig.value`
- [ ] Solo in-scope modificado; fila 006 DONE

## STOP conditions

- `MainActivity` usa `viewModel()` sin factory en un path que tu Factory rompe (p.ej. preview/tests de `MainScreen` que construyen VM distinto) → para y cita el call-site.
- `repository.shiftConfig.first()` suspende eternamente en tests (WhileSubscribed sin colector) → para; el fix requiere cambiar `SharingStarted` (fuera de scope declarado) — repórtalo en vez de improvisar.
- Cualquier cambio exige tocar `ShiftCalculator` o `SettingsScreen` más allá de imports → para.

## Maintenance notes

- Desde aquí, tests nuevos de VM usan el constructor PRIMARIO con fakes (repository fake en memoria + prefs mock) en vez de DB real.
- Revisor: comprobar que `DEFAULT` es el único lugar con `2026-05-19`/colores y que el secundario sigue siendo el usado en producción.
- Hilt/Koin siguen rechazados explícitamente hasta que haya ≥3 ViewModels o necesidad real.
