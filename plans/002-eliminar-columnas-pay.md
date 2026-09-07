# Plan 002: Eliminar columnas pay muertas de ShiftConfig

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/java/com/example/data/entity/ShiftConfig.kt app/src/main/java/com/example/data/database/AppDatabase.kt app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: S
- **Risk**: MED
- **Depends on**: plans/001-tests-base-migracion-viewmodel.md
- **Category**: tech-debt
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

El commit `0f5988b` ("fuera pagos: tabla custom_pay_dates, dots, tarjetas, leyenda y ajustes de estilo") eliminó la feature de pagos pero dejó sus columnas en la entidad. Hoy `ShiftConfig` miente: expone `showPayDates`/`payDateIndicatorStyle` que nada lee. Todo futuro dev perderá tiempo buscándolos. Quitarlos + migración v5 deja el esquema honesto. Riesgo MED solo por tocar Room; lo cubre el plan 001.

## Current state

- `app/src/main/java/com/example/data/entity/ShiftConfig.kt:17-18` hoy:
```kotlin
val showPayDates: Boolean = true,
val payDateIndicatorStyle: String = "DOT"  // "DOT", "DOLLAR", "BILL"
```
Nada en `app/src/main` las lee (verificado por búsqueda: solo aparecen en la entidad y en un test fake).
- `app/src/main/java/com/example/data/database/AppDatabase.kt:12` hoy: `@Database(entities = [ShiftConfig::class], version = 4, exportSchema = false)`, con `MIGRATION_3_4` que hace DROP de `user_events` y `custom_pay_dates`.
- Único uso en tests: `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt:37-38` (`showPayDates = true, payDateIndicatorStyle = "DOT"` en `fakeConfig()`).
- Convención: entidad de una sola fila (`@PrimaryKey val id: Int = 1`), migraciones manuales como objetos `Migration`. No hay `exportSchema`, no hay `fallbackToDestructiveMigration`.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` / `./gradlew :app:compileDebugKotlin` | exit 0 |
| Tests migración+VM | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.data.database.*" --tests "com.example.ui.viewmodel.*"` | exit 0 |
| Suite completa | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope**:

- `app/src/main/java/com/example/data/entity/ShiftConfig.kt` (quitar 2 campos)
- `app/src/main/java/com/example/data/database/AppDatabase.kt` (version 4→5 + `MIGRATION_4_5`)
- `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt` (quitar 2 args del fake)
- `app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt` (añadir caso 4→5 — el plan 001 lo creó; si no existe, créalo aquí con ese único caso)

**Out of scope** (NO tocar):

- `MainScreen.kt`, `SettingsScreen.kt`, `MainViewModel.kt` — no los necesitan
- `MIGRATION_1_3/2_3/3_4` existentes — no reescribirlas
- `gradle/libs.versions.toml`, `app/build.gradle.kts` — eso es plan 003/012
- `docs/superpowers/...`

## Git workflow

- Branch: `advisor/002-eliminar-columnas-pay`
- Commits: `refactor: elimina columnas pay muertas de ShiftConfig` + `test: migracion 4_5 sin columnas pay`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Quitar los campos de la entidad

En `ShiftConfig.kt` elimina las líneas 17-18 (`showPayDates`, `payDateIndicatorStyle`) y la coma sobrante. Resultado esperado: la data class termina en `freeLabel` (más `id`, `workDays`, `freeDays`, `referenceDate`, `referenceType`, `workColorArgb`, `freeColorArgb`, `workLabel`, `freeLabel`).

**Verify**: `grep -rn "showPayDates\|payDateIndicatorStyle" app/src/main` → sin resultados.

### Step 2: Subir DB a v5 con MIGRATION_4_5

En `AppDatabase.kt`:

1. Cambia `version = 4` → `version = 5`.
2. Añade a `.addMigrations(...)` el nuevo `MIGRATION_4_5`.
3. Define:
```kotlin
private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // SQLite >= 3.35 soporta DROP COLUMN; minSdk 24 la incluye vía bundled SQLite de Room.
        db.execSQL("ALTER TABLE shift_config DROP COLUMN showPayDates")
        db.execSQL("ALTER TABLE shift_config DROP COLUMN payDateIndicatorStyle")
    }
}
```
Si `DROP COLUMN` fallara en el entorno de test (SQLite vieja), alternativa aceptada: recrear tabla (create new → copy → drop → rename). Elige UNA y documéntala en el commit. NO uses `fallbackToDestructiveMigration`.

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` → `BUILD SUCCESSFUL`.

### Step 3: Actualizar fakes y añadir test de migración

1. En `MainScreenCalendarStabilityTest.kt:28-39` quita los dos args del `fakeConfig()`.
2. En `AppDatabaseMigrationTest.kt` añade: `migrate 4 to 5 drops pay columns` — DB v4 con ambas columnas y una fila, corre `MIGRATION_4_5`, assert: `PRAGMA table_info(shift_config)` NO contiene esas columnas y la fila conserva `workDays`/`referenceDate`.

**Verify**: tests de migración + viewmodel en verde (ver tabla), luego suite completa en verde.

## Test plan

- Nuevo/actualizado: caso `migrate 4 to 5` en `AppDatabaseMigrationTest`.
- Patrón: plan 001.
- Verificación: `testDebugUnitTest` verde; `grep showPayDates|payDateIndicatorStyle app/src` → 0 resultados en `main` (en `test` solo el nombre del test si lo mencionas, sin usos funcionales).

## Done criteria

- [ ] `.\gradlew.bat :app:testDebugUnitTest` exits 0
- [ ] `grep -rn "showPayDates\|payDateIndicatorStyle" app/src/main` vacío
- [ ] `AppDatabase` es `version = 5` con `MIGRATION_4_5` registrada
- [ ] Caso `migrate 4 to 5` existe y pasa
- [ ] `git status` solo in-scope; `plans/README.md` fila 002 DONE

## STOP conditions

- `ALTER TABLE ... DROP COLUMN` falla en el SQLite del test y la recreación de tabla pierde datos en el test → para y reporta (no improvises un destructive fallback).
- Algún archivo fuera de Scope necesita cambios para compilar (p.ej. un lector de pay oculto) → para; cita el archivo.
- La suite completa falla en tests preexistentes no relacionados dos veces → para y reporta.

## Maintenance notes

- Futuras eliminaciones de columnas siguen este mismo patrón (bump + `Migration` + caso).
- Revisor: comprobar que no se añadió `fallbackToDestructiveMigration` de paso y que el `DROP COLUMN` corre en API 24 (SQLite bundled de Room lo soporta; si hay duda, pedir prueba en emulador API 24).
- Relacionado: plan 009 endurece migraciones (exportSchema); no mezclar aquí.
