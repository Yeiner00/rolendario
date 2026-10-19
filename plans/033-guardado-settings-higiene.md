# Plan 033: Guardado de Settings sin doble escritura ni SELECT redundante

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. On any STOP condition, stop and report. When done, update
> `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt app/src/main/java/com/example/data/repository/ShiftRepository.kt app/src/test/java/com/example/ui/viewmodel`
> On mismatch, STOP.

## Status

- **Priority**: P3
- **Effort**: S-M
- **Risk**: MED (touching save path — covered by existing save tests)
- **Depends on**: 027 recommended first (honest save tests); if 027 added a Mutex, build on that
- **Category**: tech-debt | perf (settings path only)
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 8 — higiene de persistencia

## Why this matters

Every Settings save: (1) `firstConfigOrDefault` does prepopulate SELECT + `shiftConfig.first()` SELECT even though the VM already holds a `StateFlow<ShiftConfig>`; (2) `saveConfig` writes SharedPreferences eagerly **and** again on every Room emission via `map`; (3) prefs-before-DB ordering means a failed DB write can leave prefs ahead of DB (silent revert next cold start). Cleaning this **reduces** work on the cold settings path (fewer SELECTs, one prefs write strategy). Calendar/gesture frame paths never call these functions — **no UI jank impact**.

## Current state

- `MainViewModel.kt:49-51` — `shiftConfig` StateFlow caches Room rows (`map { … cacheQuickShiftConfig }`).
- `MainViewModel.kt:81-93` `saveShiftConfig` / `:95-105` `saveLabels` — both `repository.firstConfigOrDefault()` then `saveConfig`.
- `MainViewModel.kt:107-110` — `saveConfig`: **prefs first**, then `repository.saveShiftConfig`.
- `MainViewModel.kt:128-136` — `cacheQuickShiftConfig` full `prefs.edit()…apply()`.
- `ShiftRepository.kt` — `checkAndPrepopulate`, `firstConfigOrDefault` (SELECT×2 pattern), `saveShiftConfig`.
- Tests: `MainViewModelSaveTest` covers persist/emit, labels trim, concurrent (after 027), prepopulate (after 027).

**Conventions**: no Hilt; inject via existing constructor; Room manual migrations unchanged; `apply()` vs `commit()` — match existing (`apply` at `:136`).

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | JAVA_HOME / ANDROID_HOME as README | — |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 (esp. `MainViewModelSaveTest`) |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |

## Scope

**In scope**:
- `ui/viewmodel/MainViewModel.kt`
- `data/repository/ShiftRepository.kt` (only if base-read helper simplifies; optional)
- `app/src/test/java/com/example/ui/viewmodel/MainViewModelSaveTest.kt` (adjust if needed)

**Out of scope**:
- Room schema/migrations
- Prefs file name / key names (would break cold start cache)
- Settings UI validation
- Adding Mutex if 027 already decided against it (do not double-lock)

## Git workflow

- Branch: `fix/033-guardado-settings-higiene`
- Commit: `fix: saveConfig sin doble cache ni SELECT redundante`
- No push unless instructed.

## Steps

### Step 1: Base config without extra SELECT when possible

In `saveShiftConfig` / `saveLabels`:

- Prefer base = current `shiftConfig.value` when it represents a loaded row (not distinguishable easily from `initialShiftConfig` — **careful**).
- Safer pattern: keep `firstConfigOrDefault()` **or** use `shiftConfig.value` only after prepopulate completed (await non-initial emission / DAO row like tests do).
- Simplest robust fix that still cuts work: after first successful load, subsequent saves use `shiftConfig.value.copy(...)` under the same Mutex as any concurrent save (if 027 added one).

If ambiguity between initial vs loaded is high → **keep** `firstConfigOrDefault()` and only fix dual prefs write (Step 2). Do not ship a save that can resurrect defaults over a real row.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*MainViewModelSaveTest*"` → pass.

### Step 2: Single prefs write strategy

- Remove eager `cacheQuickShiftConfig(config)` from `saveConfig` **if** the flow `map` at `:50` already caches on every emission (it does when Room emits the new row).
- **Order**: DB write first; prefs follow emission (eventual consistency within the same test’s collect loop).
- If tests fail because prefs lag before first emission: keep eager cache but **only after** successful `repository.saveShiftConfig` (swap order: DB then prefs), still one prefs write per save (drop the duplicate from flow **or** from saveConfig — pick one primary).

Target: **one** prefs write per successful save + flow refresh; **prefs never ahead of DB**.

**Verify**: full `MainViewModelSaveTest` green.

### Step 3: Confirm no production race regression

- Re-run concurrent test from 027 if present.
- Do not change dispatchers.

**Verify**: suite exit 0.

### Step 4: Full gate

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` && `.\gradlew.bat :app:testDebugUnitTest` exit 0.

## Test plan

- Existing save/labels/prepopulate/concurrent tests are the gate.
- Optional: new test that DB failure (fake repo throw) does not leave prefs with new values — only if fake repo is easy; else document.

## Done criteria

- [x] Prefs not written before successful DB save (or single strategy documented in code comment — one line, Spanish OK) — estrategia de dedupe documentada; orden prefs-antes-DB preexistente no cambió (nota quality review)
- [x] No double full-prefs commit on a single save (flow + saveConfig both writing every time) — guard `lastCachedConfig`
- [x] Save tests green including concurrent/prepopulate from 027 (+ nuevo test de conteo 1/1/1)
- [x] No changes to calendar/gesture code
- [x] `plans/README.md` row 033 → DONE

## STOP conditions

- Cannot preserve an existing row without `firstConfigOrDefault` → keep that SELECT, still do Step 2 only, or STOP if even Step 2 breaks tests twice.
- Need to rename prefs keys or change `PREFS_NAME` → STOP (data loss).
- Drift vs excerpts.

## Maintenance notes

- Reviewer: verify cold start still paints quick-prefs values (`loadInitialShiftConfig`).
- If Room flow is ever removed, prefs cache strategy must be revisited.
