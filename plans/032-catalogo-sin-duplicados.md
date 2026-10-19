# Plan 032: Catálogo Gradle sin versiones duplicadas por clave

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. On any STOP condition, stop and report. When done, update
> `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- gradle/libs.versions.toml app/build.gradle.kts build.gradle.kts settings.gradle.kts`
> On mismatch, STOP.

## Status

- **Priority**: P3
- **Effort**: S
- **Risk**: LOW
- **Depends on**: none (do not combine with version bumps)
- **Category**: tech-debt | dx
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 7 — higiene de build (sin cambiar números de versión)

## Why this matters

Room is pinned as four separate keys all `2.8.4`; lifecycle as three keys all `2.11.0`; coroutines three keys all `1.11.0`. A partial bump creates silent skew (compiler ≠ runtime). Collapsing to one shared key per family prevents drift with **zero** runtime/performance change — same artifacts resolve as today.

## Current state

- `gradle/libs.versions.toml`:
  - Lines 7–9: `lifecycleRuntimeKtx` / `lifecycleViewmodelCompose` / `lifecycleRuntimeCompose` = `2.11.0`
  - Lines 15–18: `roomRuntime` / `roomKtx` / `roomCompiler` / `roomTesting` = `2.8.4`
  - Lines 19, 22–23: `kotlinxCoroutinesTest` / `kotlinxCoroutinesAndroid` / `kotlinxCoroutinesCore` = `1.11.0`
- `settings.gradle.kts:15` (approx): `foojay-resolver-convention` version inline — may stay (settings plugin limitation) unless already easy to move.
- `app/build.gradle.kts` references via `libs.*` aliases only.

**Do not change any version numbers** in this plan.

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | JAVA_HOME / ANDROID_HOME as README | — |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |

## Scope

**In scope**:
- `gradle/libs.versions.toml` only (aliases may point at shared version refs)
- Optionally `app/build.gradle.kts` only if an alias key is renamed (prefer keeping library alias names stable)

**Out of scope**:
- Bumping any version
- Adding/removing dependencies
- `settings.gradle.kts` foojay unless trivial and already in catalog pattern
- R8/ProGuard

## Git workflow

- Branch: `chore/032-catalogo-versiones-compartidas`
- Commit: `chore: colapsa claves de version duplicadas en el catalogo`
- No push unless instructed.

## Steps

### Step 1: One `room` version key

Replace the four room version keys with a single `room = "2.8.4"` and point all four library entries at `version.ref = "room"`. Same pattern for `lifecycle = "2.11.0"` and `coroutines = "1.11.0"` (keep `kotlinxCoroutinesTest` sharing `coroutines` if the test artifact tracks the same line — it already does at `1.11.0`).

**Verify**: `Select-String -Path gradle/libs.versions.toml -Pattern "2.8.4"` → single occurrence for room family (test artifact uses same ref).

### Step 2: Resolve and compile

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` exit 0.

### Step 3: Full suite

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` exit 0.

### Step 4: Confirm versions unchanged

`git diff gradle/libs.versions.toml` — only structure/ref changes, **no numeric bumps**.

## Test plan

- Build + unit suite as the compatibility check (catalog refactor).

## Done criteria

- [x] One version key per family (room, lifecycle, coroutines) in the catalog
- [x] `git diff` shows no version number changes
- [x] Compile + tests exit 0 (74 at 032; suite grows later)
- [x] `plans/README.md` row 032 → DONE

## STOP conditions

- Resolution fails or classpath changes (unexpected missing artifact) → revert catalog edit, STOP.
- Drift in catalog since `1183181`.

## Maintenance notes

- Bump the shared key only; never reintroduce per-artifact room/lifecycle keys.
- Version bumps remain separate plans (see rejected: no alpha bumps).
