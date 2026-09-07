# Plan 001: Tests base para migraciones Room y guardado de MainViewModel

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/java/com/example/data/database/AppDatabase.kt app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt app/src/test`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: M
- **Risk**: LOW
- **Depends on**: none
- **Category**: tests
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

No hay ningún test de migración Room (versión 4 con `DROP TABLE user_events/custom_pay_dates`) ni de `saveShiftConfig`/`saveLabels`/`checkAndPrepopulate`. Los planes 002 (eliminar columnas pay) y 006 (DI de ViewModel) tocan exactamente ese código. Sin esta red, el executor puede corromper datos de usuarios al actualizar. Este plan es la red que desbloquea todo lo demás.

## Current state

Relevant files and roles:

- `app/src/main/java/com/example/data/database/AppDatabase.kt` — DB v4, migraciones 1→3, 2→3, 3→4 (DROP de tablas). Líneas 34-52:
```kotlin
private val MIGRATION_1_3 = object : Migration(1, 3) {
    override fun migrate(db: SupportSQLiteDatabase) { addShiftLabels(db) }
}
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) { addShiftLabels(db) }
}
// Limpieza integral: tablas de anotaciones y fechas de pago eliminadas.
private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS user_events")
        db.execSQL("DROP TABLE IF EXISTS custom_pay_dates")
    }
}
```
- `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:62-92` — `saveShiftConfig`/`saveLabels` leen `shiftConfig.value` y escriben vía repository; `saveConfig` actualiza prefs + DB.
- `app/src/main/java/com/example/data/repository/ShiftRepository.kt:16-22` — `checkAndPrepopulate` inserta `ShiftConfig()` si no hay fila.
- Patrón de test existente a imitar: `app/src/test/java/com/example/ui/viewmodel/MainViewModelTest.kt` (Robolectric, `@Config(sdk = [36])`, crea ViewModel con `ApplicationProvider.getApplicationContext`, limpia `turnosync_prefs` con `.edit().clear().commit()`). Ver también `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt:73-81` para el patrón de limpieza de prefs.
- Convención de commits observada en `git log --oneline`: `test: ...`, `fix: ...`, `feat: ...`, `perf: ...`, `chore: ...`, `docs: ...`.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Unit tests (all) | `.\gradlew.bat :app:testDebugUnitTest` / `./gradlew :app:testDebugUnitTest` | exit 0, `BUILD SUCCESSFUL` |
| Single class | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.data.database.AppDatabaseMigrationTest"` | exit 0 |
| Compile Kotlin | `.\gradlew.bat :app:compileDebugKotlin` / `./gradlew :app:compileDebugKotlin` | exit 0 |

No hay lint ni typecheck separados; la compilación Kotlin es la puerta.

## Scope

**In scope** (únicos archivos a modificar/crear):

- `app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt` (crear)
- `app/src/test/java/com/example/ui/viewmodel/MainViewModelSaveTest.kt` (crear)
- `app/build.gradle.kts` — SOLO si falta `androidx.room:room-testing` en `testImplementation`; añadirlo vía catálogo si es necesario (ver paso 1)

**Out of scope** (NO tocar aunque parezca relacionado):

- `app/src/main/...` — ningún cambio de producción en este plan
- `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt` — no modificar tests existentes
- Actualizar versiones del catálogo — eso es el plan 012
- `docs/superpowers/...` — specs históricas, no tocar

## Git workflow

- Branch: `advisor/001-tests-base-migracion-viewmodel`
- Commit por archivo de test; estilo: `test: migraciones Room 1_3/2_3/3_4` y `test: guardado de MainViewModel y prepopulate`
- Do NOT push ni abrir PR salvo indicación del operador.

## Steps

### Step 1: Confirmar disponibilidad de room-testing

Abre `gradle/libs.versions.toml` y `app/build.gradle.kts`. Busca `room-testing` o `androidx-room-testing`.

- Si NO existe: añade versión `roomTesting = "2.7.0"` (misma que `roomRuntime`) y librería `androidx-room-testing = { group = "androidx.room", name = "room-testing", version.ref = "roomTesting" }`, más `testImplementation(libs.androidx.room.testing)` en `app/build.gradle.kts`.
- Si existe: no toques nada de build.

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` → `BUILD SUCCESSFUL`.

### Step 2: Crear AppDatabaseMigrationTest

Crear `app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt` con Robolectric (`@RunWith(RobolectricTestRunner::class)`, `@Config(sdk = [36])`), modelo tras `androidx.room:room-testing` (`MigrationTestHelper`). Casos mínimos:

1. `migrate 3 to 4 drops legacy tables` — crea DB v3 con tablas `user_events` y `custom_pay_dates` (una fila cada una) + `shift_config`, corre `MIGRATION_3_4`, assert: `shift_config` conserva su fila, `user_events`/`custom_pay_dates` ya no existen (query a `sqlite_master` devuelve 0 filas).
2. `migrate 2 to 3 adds label columns` — crea DB v2 `shift_config` SIN `workLabel`/`freeLabel`, corre `MIGRATION_2_3`, assert: `PRAGMA table_info(shift_config)` contiene ambas columnas y la fila conserva `workDays`.
3. `migrate 1 to 4 chain preserves config` — corre la cadena 1→3→4 sobre una DB v1 y assert: fila preservada, tablas legacy ausentes.

Para exponer las migraciones al test sin cambiar visibilidad pública más de lo necesario, usa el mismo paquete o un `@VisibleForTesting` mínimo. NO cambies la lógica de migración en este plan.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.data.database.AppDatabaseMigrationTest"` → 3 tests pass.

### Step 3: Crear MainViewModelSaveTest

Crear `app/src/test/java/com/example/ui/viewmodel/MainViewModelSaveTest.kt`, modelo tras `MainViewModelTest.kt` + patrón de limpieza de prefs de `MainScreenCalendarStabilityTest.kt:73-81` (clear + commit antes de cada test). Casos:

1. `saveShiftConfig persists and emits` — guarda `work=6, free=4, refDate="2026-01-05", refType="FREE"`, espera a que `viewModel.shiftConfig` emita esos valores (usa ` Turbine`-less: `waitUntil` con timeout o `first { }` con `runTest` + `UnconfinedTestDispatcher` si hace falta; lo más simple y robusto en este repo es `composeTestRule.waitUntil`-style o polling con timeout 5s sobre `viewModel.shiftConfig.value`).
2. `saveLabels trims and defaults blanks` — guarda `"  "` y `"Descanso "`; assert `workLabel == "Trabajo"` y `freeLabel == "Descanso"`.
3. `checkAndPrepopulate inserts default when empty` — con DB fresca (desinstala/clear), crea ViewModel, assert `shiftConfig` emite defaults `workDays=8, freeDays=8`.

Aislamiento: cada test limpia `turnosync_prefs` y usa `ApplicationProvider.getApplicationContext<Application>()`. Si Room persiste entre tests, cierra con `AppDatabase` en memoria o borra el fichero `turnosync_database` vía `context.deleteDatabase("turnosync_database")` en `@Before`.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.viewmodel.MainViewModelSaveTest"` → 3 tests pass.

### Step 4: Corrida completa

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` → `BUILD SUCCESSFUL`, todos los tests (existentes + 6 nuevos) en verde.

## Test plan

- Nuevos: `AppDatabaseMigrationTest` (3 casos), `MainViewModelSaveTest` (3 casos).
- Patrón estructural: `MainViewModelTest.kt` (Robolectric + sdk 36) y limpieza de prefs de `MainScreenCalendarStabilityTest.kt:73-81`.
- Verificación: tabla de comandos; conteo esperado: 6 tests nuevos en verde + suite completa en verde.

## Done criteria

Machine-checkable. ALL must hold:

- [ ] `.\gradlew.bat :app:testDebugUnitTest` exits 0
- [ ] `AppDatabaseMigrationTest` existe con ≥3 tests y pasan
- [ ] `MainViewModelSaveTest` existe con ≥3 tests y pasan
- [ ] `git status --short` solo muestra los 2 (ó 3 con build) archivos in-scope
- [ ] `plans/README.md` fila 001 marcada DONE

## STOP conditions

Stop and report back (do not improvise) if:

- `room-testing:2.7.0` no resuelve (offline / repo sin acceso a mavenCentral) tras un reintento.
- Las migraciones `MIGRATION_*` son `private` y no hay forma de probarlas sin hacerlas públicas y el cambio de visibilidad rompe `compileDebugKotlin`.
- `testDebugUnitTest` falla en tests PREEXISTENTES (no causados por tus archivos nuevos) dos veces seguidas.
- La DB real no se puede aislar entre tests (filas de un test contaminan otro) y requeriría DI — anótalo y para; eso es el plan 006, no lo implementes aquí.

## Maintenance notes

- Si se añade una migración v5 (plan 002/009), añadir aquí un caso `migrate 4 to 5` siguiendo el mismo patrón.
- Revisor: mirar aislamiento (clear prefs + deleteDatabase en `@Before`) y que ningún test toque la red.
- Diferido: tests de UI de Settings (plan 004 los añadirá si hacen falta).
