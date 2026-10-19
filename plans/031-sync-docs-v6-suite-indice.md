# Plan 031: Sincronizar docs e índice de planes (v6, suite real, filas 023/025)

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. On any STOP condition, stop and report. When done, update
> `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- README.md AGENTS.md plans/README.md app/src/main/java/com/example/data/database/AppDatabase.kt`
> On mismatch, STOP.

## Status

- **Priority**: P2
- **Effort**: S
- **Risk**: LOW (docs only + one measured test count)
- **Depends on**: best after 026–030 so counts/facts include those changes (if run earlier, re-count at the end)
- **Category**: docs
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 6 — documentación

## Why this matters

Docs that lie are worse than missing docs: README/AGENTS still say **DB v5** and **38 tests** while the code is **v6** (~70 `@Test` annotations) and the plans index skips rows 023/025. Executors and STOP conditions calibrate against those numbers; wrong floors miss real regressions.

## Current state

- `app/src/main/java/com/example/data/database/AppDatabase.kt:27` — `version = 6`; `MIGRATION_5_6` at `:77-82`.
- `app/schemas/com.example.data.database.AppDatabase/5.json` and `6.json` exist.
- `README.md:55` — table says “DB v5, migración 4→5 sin columnas de pago”.
- `AGENTS.md:23` — “DB actual v5”.
- `AGENTS.md:15` — “Suite actual: 38 pruebas”.
- `README.md:33` — “línea base 38 en main; planes 018/020/021 la amplían”.
- `plans/README.md` table jumps 022 → 024; files exist: `plans/023-header-estatica-mes-anio.md` (merged work), `plans/025-device-gesture-performance.md` (Estado: IN PROGRESS, untracked).
- Suite count at `1183181`: **70** `@Test` annotations under `app/src/test` (re-run count after other plans).

**Conventions**: Spanish docs; conventional commits `docs:`.

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | JAVA_HOME / ANDROID_HOME as README | — |
| Tests (count + green) | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |
| Count annotations | `Select-String -Path (Get-ChildItem -Recurse app/src/test -Filter *.kt).FullName -Pattern "@Test"` | note count |

## Scope

**In scope**:
- `README.md`
- `AGENTS.md`
- `plans/README.md` (rows + any stale “DB v5” / counts in the index header only)

**Out of scope**:
- `docs/superpowers/**` (historical)
- Production code, Gradle, schemas
- Rewriting whole README structure

## Git workflow

- Branch: `docs/031-sync-v6-suite-indice`
- Commit: `docs: sincroniza DB v6, conteo de suite e indice 023/025`
- No push unless instructed.

## Steps

### Step 1: Measure suite

Run `:app:testDebugUnitTest`; record pass/fail and count `@Test` (and note if some are `@Ignore`).

**Verify**: suite exit 0; count recorded (expected ~70 ± changes from 027–029).

### Step 2: Fix DB version lines

- `README.md` table row → mention **DB v6**, migración 4→5 (pay columns) **and** 5→6 (color columns).
- `AGENTS.md` → “DB actual v6”.

**Verify**: `Select-String -Path README.md,AGENTS.md -Pattern "v5"` → no remaining “DB … v5” / “DB actual v5” (allow historical “4→5” mentions).

### Step 3: Fix test-count lines

- `AGENTS.md:15` — “Suite actual: ≥ N pruebas” (N = measured floor, prefer `≥` over brittle exact if flaky count).
- `README.md:33` — same floor; remove stale “línea base 38” or rephrase as historical baseline if useful.

**Verify**: strings updated; suite still green.

### Step 4: Plans index rows 023 and 025

Add to the status table in `plans/README.md`:

| 023 | header estatica mes/anio … (title from file) | … | … | … | DONE |
| 025 | device gesture performance | P1 | S-M | — | IN PROGRESS |

Read `plans/023-header-estatica-mes-anio.md` header for priority/effort; `025` file says IN PROGRESS.

Also add rows **026–031** (this batch) with Status TODO if not already present when this plan runs (index may be updated by the advisor in the same wave — do not duplicate rows).

**Verify**: every `plans/0NN-*.md` file has exactly one table row.

### Step 5: Full gate

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` exit 0; `git status` only docs/paths in scope (+ index).

## Test plan

- Docs-only: verification is suite green + grep for stale strings.

## Done criteria

- [x] No “DB actual v5” / README claims DB v5 as current
- [x] AGENTS/README test floor matches measured suite (≥ N) — 74
- [x] Every `plans/0*.md` has an index row (including 023, 025, 026–031)
- [x] `.\gradlew.bat :app:testDebugUnitTest` exits 0
- [x] `plans/README.md` row 031 → DONE

## STOP conditions

- Suite not green when this plan starts → fix or run after red plans are resolved; STOP if red for reasons outside docs.
- 023/025 files missing (index would invent them) → STOP.

## Maintenance notes

- Update AGENTS suite floor whenever a large test plan lands.
- Never let README diverge from `AppDatabase` `version =`.
