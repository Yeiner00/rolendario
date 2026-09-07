# Plan 009: Endurecer migraciones Room (exportSchema + idempotencia)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/java/com/example/data/database/AppDatabase.kt app/build.gradle.kts`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P2
- **Effort**: S
- **Risk**: LOW
- **Depends on**: plans/001-tests-base-migracion-viewmodel.md, plans/002-eliminar-columnas-pay.md
- **Category**: tech-debt
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

`AppDatabase` tiene `exportSchema = false`, así que ningún diff de esquema es revisable, y `addShiftLabels()` corre `ALTER TABLE ... ADD COLUMN` incondicional en `MIGRATION_1_3` y `MIGRATION_2_3` (`AppDatabase.kt:54-57`) — si alguna ruta la ejecutara dos veces, crashea por columna duplicada. Tras los planes 001/002 (v5), dejar esto endurecido evita que la próxima migración repita el patrón frágil. Cambio pequeño, preventivo.

## Current state

```kotlin
@Database(entities = [ShiftConfig::class], version = 4, exportSchema = false) // v5 tras plan 002
...
.addMigrations(MIGRATION_1_3, MIGRATION_2_3, MIGRATION_3_4 /* + MIGRATION_4_5 tras 002 */)
private fun addShiftLabels(db: SupportSQLiteDatabase) {
    db.execSQL("ALTER TABLE shift_config ADD COLUMN workLabel TEXT NOT NULL DEFAULT 'Trabajo'")
    db.execSQL("ALTER TABLE shift_config ADD COLUMN freeLabel TEXT NOT NULL DEFAULT 'Libre'")
}
```
Rutas reales: v1→(1_3)→3→(3_4)→4; v2→(2_3)→3→4; v3→4. Hoy no hay doble ejecución, pero nada la impide estructuralmente. No hay `schemas/` commiteados ni `fallbackToDestructiveMigration` (bien — no añadirlo).
- Patrón de test: `AppDatabaseMigrationTest` (plan 001) ya cubre 1_3/2_3/3_4/4_5.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Tests DB | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.data.database.*"` | exit 0 |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope**:

- `app/src/main/java/com/example/data/database/AppDatabase.kt` (exportSchema + guardas idempotentes)
- `app/build.gradle.kts` (argumento de schema dir, 3 líneas)
- `app/schemas/**` (json generados que SE COMMITEAN)
- `app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt` (1 caso de idempotencia si es barato)

**Out of scope** (NO tocar):

- Lógica de negocio, nuevas migraciones de contenido, `ShiftConfig`, ViewModel, UI
- `fallbackToDestructiveMigration` — prohibido añadirlo
- Reescribir migraciones viejas más allá de hacerlas idempotentes

## Git workflow

- Branch: `advisor/009-endurecer-migraciones`
- Commit: `chore: exporta esquema Room y hace migraciones idempotentes`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Activar exportSchema

1. En `app/build.gradle.kts`, dentro de `android { defaultConfig { ... } }` añade:
```kotlin
javaCompileOptions { annotationProcessorOptions { arguments += mapOf("room.schemaLocation" to "$projectDir/schemas") } }
```
(Con KSP es `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` — usa la variante que compile en este proyecto; solo UNA.)
2. En `AppDatabase.kt` cambia `exportSchema = false` → `true`.
3. Compila y commitea los `app/schemas/*.json` generados.

**Verify**: `compileDebugKotlin` verde + `app/schemas/` contiene json versionados.

### Step 2: Hacer addShiftLabels idempotente

Envuelve cada `ALTER` en guarda `PRAGMA table_info`:
```kotlin
private fun hasColumn(db: SupportSQLiteDatabase, table: String, col: String): Boolean {
    db.query("SELECT name FROM pragma_table_info(?)", arrayOf(table)).use { c ->
        while (c.moveToNext()) if (c.getString(0) == col) return true
    }
    return false
}
private fun addShiftLabels(db: SupportSQLiteDatabase) {
    if (!hasColumn(db, "shift_config", "workLabel")) db.execSQL("ALTER TABLE shift_config ADD COLUMN workLabel TEXT NOT NULL DEFAULT 'Trabajo'")
    if (!hasColumn(db, "shift_config", "freeLabel")) db.execSQL("ALTER TABLE shift_config ADD COLUMN freeLabel TEXT NOT NULL DEFAULT 'Libre'")
}
```
Si `pragma_table_info(?)` con bind no funciona en el SQLite del dispositivo de test, usa `PRAGMA table_info(shift_config)` sin binds (aceptado). NO cambies el DEFAULT ni el tipo.

**Verify**: tests DB verdes; añade caso `re-running labels migration is no-op` (corre `MIGRATION_2_3` dos veces sobre la misma DB, assert conserva datos) si cuesta <15 líneas; si cuesta más, sáltalo y documéntalo.

## Test plan

- Reutiliza `AppDatabaseMigrationTest`; +1 caso idempotencia si barato.
- Verificación: tests DB + suite verde; `git status` muestra `app/schemas/*.json` nuevos (esperado y deseado).

## Done criteria

- [ ] `exportSchema = true` y `app/schemas/` commiteado con json de v5 (o versión vigente)
- [ ] `addShiftLabels` con guardas; doble ejecución no crashea (probado o razonado en el commit si el test se omitió)
- [ ] `testDebugUnitTest` exits 0; solo in-scope; fila 009 DONE

## STOP conditions

- KSP/AGP 9.2.1 no genera schemas con ninguna de las dos variantes de config tras dos intentos → para y reporta el log (no inventes paths).
- `PRAGMA table_info` no disponible en el Robolectric SQLite y la guarda no se puede probar → para en vez de dejar código sin probar.
- Cualquier error pide `fallbackToDestructiveMigration` como "fix fácil" → prohibido; para y reporta.

## Maintenance notes

- Desde aquí TODA migración nueva incluye su json de esquema en el mismo commit + caso en `AppDatabaseMigrationTest`.
- Revisor: comprobar que los json corresponden a la versión vigente y que ningún DEFAULT cambió de paso.
- No mezclar con plan 012 (bumps): Room 2.7.0 se mantiene aquí.
