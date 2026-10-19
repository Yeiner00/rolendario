# Plan 034: Extraer subscreens de SettingsScreen sin cambiar comportamiento

> Estado vigente (2026-10-19): reabierto tras la auditoría 037. El plan 038 coordina la ejecución y el índice refleja su avance. Las casillas marcadas más abajo son un registro histórico que no demuestra implementación en el árbol integrado.

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. On any STOP condition, stop and report. When done, update
> `plans/README.md`.
>
> **Drift check (run first)**: `git diff --stat 1183181..HEAD -- app/src/main/java/com/example/ui/screens/SettingsScreen.kt app/src/test/java/com/example/ui/screens`
> On mismatch, STOP.

## Status

- **Priority**: P3
- **Effort**: M
- **Risk**: MED (semantics/testTags — mechanical extraction only)
- **Depends on**: 027, 028 (stable settings tests); do after 029 if import cleanup touched screens
- **Category**: tech-debt
- **Planned at**: commit `1183181`, 2026-09-22
- **Fase**: 9 — estructura (solo si 026–033 verdes)

## Why this matters

`SettingsScreen.kt` is the largest file (~445 lines) with both sub-screens inline in a `when (subScreen)` inside `LazyColumn` items. Every settings change collides there. Extracting composables is **pure structure**: same tags, same validation, same composition order — **zero runtime behavior change**, no extra allocation worth measuring (same composable invocations). Only do this when earlier phases are green; it is not a product fix.

## Current state

- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` (~445 lines):
  - `when (subScreen)` at ~`:223+`
  - `SettingsSubCategory.SHIFT_CONFIG` branch ~`:224-380` (~156-line `item { Card … }`)
  - Labels branch and shell/`AnimatedContent` in same file
- Tests depending on tags/order: `SettingsFormSemanticsTest`, `SettingsBackTest`, `SettingsValidationTest` — **must stay green without test edits** if extraction is truly mechanical (if a test must change, STOP and reassess).
- Validation stays where plan 004 put it (inline decision — do not move validators unless purely mechanical import).

**Conventions**: same package `com.example.ui.screens`; internal composables; Spanish UI strings unchanged.

## Commands you will need

| Purpose | Command | Expected |
|---------|---------|----------|
| Env | JAVA_HOME / ANDROID_HOME as README | — |
| Tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |

## Scope

**In scope**:
- `SettingsScreen.kt`
- New siblings e.g. `SettingsShiftConfigSection.kt`, `SettingsLabelsSection.kt` (names flexible)
- Only if compile demands: imports

**Out of scope**:
- Changing validation rules, strings, testTags, navigation
- Theme/motion
- Any test file changes (if a test must change → STOP)

## Git workflow

- Branch: `refactor/034-split-settings`
- Commit: `refactor: extrae subscreens de SettingsScreen`
- No push unless instructed.

## Steps

### Step 1: Extract SHIFT_CONFIG `item` body

Cut the `Card`/`Column` body of the SHIFT_CONFIG branch into a `@Composable internal fun SettingsShiftConfigSection(...)` taking the same state/callbacks the lambda already closes over (hoist params explicitly — same types).

Call it from the original `item { }` with identical modifiers/testTags.

**Verify**: `.\gradlew.bat :app:testDebugUnitTest --tests "*Settings*"` → exit 0.

### Step 2: Extract labels branch the same way

**Verify**: same tests exit 0.

### Step 3: Full suite + line count

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` exit 0; `SettingsScreen.kt` substantially smaller (shell + when only).

## Test plan

- No new tests; existing Settings trio is the regression net.

## Done criteria

- [x] SHIFT_CONFIG and labels bodies live in sibling composables
- [x] Zero test file modifications (`git status` on `app/src/test` clean for this plan)
- [x] All Settings tests + full suite exit 0 (75)
- [x] No testTag/string changes
- [x] `plans/README.md` row 034 → DONE

## STOP conditions

- Any Settings test fails and the fix requires editing the test or changing tags/order → STOP (extraction not mechanical enough).
- Drift vs excerpts.
- Urge to “improve” UI while extracting → forbidden.

## Maintenance notes

- New settings UI goes into the section file, not back into a mega-file.
- Reviewer: diff should be almost pure code motion.
