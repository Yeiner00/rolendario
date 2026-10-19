# Plan 026: Migraciones Room portables (sin `DROP COLUMN`) validadas con schemas exportados

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- app/src/main/java/com/example/data/database/AppDatabase.kt app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt app/schemas`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: M
- **Risk**: MED
- **Depends on**: none (plan 001 harness already exists)
- **Category**: migration
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 1 — integridad de datos

## Why this matters

`MIGRATION_4_5` and `MIGRATION_5_6` run `ALTER TABLE … DROP COLUMN`, which needs SQLite ≥ 3.35 (Android 14 / API 34+). `minSdk = 24`, so any device on API 24–33 that upgrades the DB throws mid-migration, Room rolls back, and the app crashes on every launch — `fallbackToDestructiveMigration` is forbidden, so there is no recovery. Tests never catch this because they run `@Config(sdk = [36])` on modern SQLite. Rewriting both migrations as table rebuilds (SQLite 3.9+) and validating against exported schemas makes upgrades safe on all supported APIs without any runtime cost after the one-time migration.

## Current state

- `app/src/main/java/com/example/data/database/AppDatabase.kt` — Room DB; `version = 6`, `exportSchema = true` (line 27).
  - Lines 70–75: `MIGRATION_4_5` runs two `DROP COLUMN` statements (`showPayDates`, `payDateIndicatorStyle`).
  - Lines 77–82: `MIGRATION_5_6` runs two `DROP COLUMN` statements (`workColorArgb`, `freeColorArgb`).
  - Line 43: migrations registered: `MIGRATION_1_3, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6`.
  - Lines 84–99: `hasColumn` + `addShiftLabels` already use the portable `PRAGMA table_info` / guarded `ADD COLUMN` pattern — match that style.
- `app/build.gradle.kts:14` — `minSdk = 24`.
- `app/schemas/com.example.data.database.AppDatabase/5.json` and `6.json` — exported schemas exist only for v5 and v6 (none for 1–4).
- `app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt`:
  - Lines 27–31: `MigrationTestHelper` rule is declared but **`runMigrationsAndValidate` is never called**.
  - Lines 202–231: `migrate 4 to 5 drops pay columns` — hand-built V3 shape + raw `getMigration(...).migrate(db)` + `PRAGMA` asserts.
  - Lines 233–273: `migrate 5 to 6 drops color columns` — hand-built pre-v6 shape + same pattern.
  - Line 20: `@Config(sdk = [36])` (all migration tests).
- Target schema after 5→6 is exactly `6.json` line 9:
  `CREATE TABLE IF NOT EXISTS \`shift_config\` (\`id\` INTEGER NOT NULL, \`workDays\` INTEGER NOT NULL, \`freeDays\` INTEGER NOT NULL, \`referenceDate\` TEXT NOT NULL, \`referenceType\` TEXT NOT NULL, \`workLabel\` TEXT NOT NULL, \`freeLabel\` TEXT NOT NULL, PRIMARY KEY(\`id\`))`

**Convention**: Spanish comments for domain intent; English/neutral for mechanical code. Commits: `fix/`, `test/`, `chore/` prefixes (see `git log`).

## Commands you will need

| Purpose | Command | Expected on success |
|---------|---------|---------------------|
| Env | `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"; $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` | — |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0, all pass |

## Scope

**In scope**:
- `app/src/main/java/com/example/data/database/AppDatabase.kt`
- `app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt`

**Out of scope** (do NOT touch):
- DB version bump, new migrations, entity/DAO changes
- `fallbackToDestructiveMigration` of any kind
- Migrations 1→3, 2→3, 3→4 (already portable / out of scope)
- `MainViewModel`, prefs, UI
- Any file outside the in-scope list (working tree may have unrelated WIP — leave it)

## Git workflow

- Branch: `fix/026-migraciones-portables` (or work on current branch if operator says so)
- Commits: `fix: migraciones DROP COLUMN portables a table rebuild` and `test: valida migraciones 4→5 y 5→6 con MigrationTestHelper`
- Do NOT push unless instructed.

## Steps

### Step 1: Rewrite `MIGRATION_4_5` as a table rebuild

In `AppDatabase.kt`, replace the body of `MIGRATION_4_5` so it:

1. Creates `shift_config_new` with the **v5** columns (all current columns minus `showPayDates` / `payDateIndicatorStyle`, plus the two color columns that still exist at v5):
   - `id, workDays, freeDays, referenceDate, referenceType, workColorArgb, freeColorArgb, workLabel, freeLabel` — confirm against `app/schemas/.../5.json` `createSql` before writing SQL.
2. `INSERT INTO shift_config_new (cols…) SELECT cols… FROM shift_config` (explicit column list, same order both sides).
3. `DROP TABLE shift_config`.
4. `ALTER TABLE shift_config_new RENAME TO shift_config`.

No `DROP COLUMN` strings may remain in this migration.

**Verify**: `Select-String -Path app/src/main/java/com/example/data/database/AppDatabase.kt -Pattern "DROP COLUMN"` → only `MIGRATION_5_6` still matches (until Step 2).

### Step 2: Rewrite `MIGRATION_5_6` the same way

Target shape = **v6** (`6.json` line 9): `id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel` (no color columns, no pay columns).

Same rebuild sequence as Step 1. Keep both migrations free of `DROP COLUMN`.

**Verify**: `Select-String -Path app/src/main/java/com/example/data/database/AppDatabase.kt -Pattern "DROP COLUMN"` → **no matches**.

### Step 3: Wire `runMigrationsAndValidate` for 4→5 and 5→6

In `AppDatabaseMigrationTest.kt`, add tests (keep existing raw-SQL tests if they still pass, or replace them — prefer **replace** the two DROP tests so there is one way to validate):

- Use `helper.runMigrationsAndValidate(...)` with:
  - start version 4 → end 5 for the 4→5 path (create in-memory DB at v4 shape first — hand model must match `5.json` **pre**-migration columns, i.e. include pay + color columns),
  - start version 5 → end 6 for 5→6 (seed from the same V5 shape; `5.json` is the schema **after** 4→5, which is exactly the input to 5→6).
- Follow Room’s `MigrationTestHelper` API as already imported (line 5). Schemas load from `app/schemas` via the KSP `room.schemaLocation` already set in `app/build.gradle.kts:69-71`.
- Do **not** invent schemas for versions 1–4 (they do not exist — do not commit fake JSON).

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` → exit 0; new/updated migration tests listed as passed.

### Step 4: Prove no `DROP COLUMN` remains and full suite green

**Verify**:
1. `Select-String -Path app/src/main/java/com/example/data/database/AppDatabase.kt -Pattern "DROP COLUMN"` → no matches.
2. `.\gradlew.bat :app:compileDebugKotlin` → exit 0.
3. `.\gradlew.bat :app:testDebugUnitTest` → exit 0.

## Test plan

- Keep/extend: `migrate 4 to 5` and `migrate 5 to 6` (via helper validation of final schema against exported JSON).
- Keep: `migrate 3 to 4`, `migrate 2 to 3`, chain, idempotent labels — unchanged.
- Pattern: existing `AppDatabaseMigrationTest` structure (reflection `getMigration`, Robolectric `@Config(sdk = [36])`).
- Optional extra assert: after rebuild migrations, `PRAGMA table_info(shift_config)` column set equals expected set (defense in depth if helper API differs).

## Done criteria

- [x] `Select-String … "DROP COLUMN" AppDatabase.kt` → no matches
- [x] `.\gradlew.bat :app:compileDebugKotlin` exits 0
- [x] `.\gradlew.bat :app:testDebugUnitTest` exits 0 (69 tests)
- [x] Validación de esquema 4→5 y 5→6 contra `5.json`/`6.json` (equivalente documentado: PRAGMA+JSON; `MigrationTestHelper` no carga assets en unit tests)
- [x] No files outside scope modified
- [x] `plans/README.md` row 026 → DONE

## STOP conditions

- `5.json` / `6.json` missing or unreadable → STOP (cannot validate).
- Hand-built pre-v5 shape disagrees with `5.json` columns → STOP and report the column diff; do not guess.
- Helper validation fails after rebuild SQL looks correct → re-read Room identity hash issues; if unresolved after two attempts → STOP.
- A step requires editing entities, DAOs, or bumping `version` → out of scope, STOP.
- In-scope excerpts no longer match live code (drift since `1183181`).

## Maintenance notes

- Future column drops must use this rebuild pattern (never `DROP COLUMN`) while `minSdk < 34`.
- Adding schema JSON for v1–4 is a separate archaeology task (git history); do not block this plan on it.
- Reviewer: compare rebuild SELECT column lists against the source schema JSON line-by-line.
