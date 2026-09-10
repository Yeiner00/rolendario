# Plan 020: Bumps seguros sin SDK (Room 2.8.4 + Coroutines 1.11; resto→021) — r3

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat bc708cc..HEAD -- gradle/libs.versions.toml app/build.gradle.kts`
> Expected: exactly the 4-line Room bump (commit `38722a6` from r2 execution).
> If the diff shows anything else in those files, compare with "Current state"
> and treat a mismatch as STOP.

## Status

- **Priority**: P1
- **Effort**: S (r3: un solo bump restante)
- **Risk**: LOW
- **Depends on**: none (hacer ANTES de 021)
- **Category**: migration
- **Planned at**: commit `bc708cc`, 2026-09-08, r3 tras STOP parcial de r2

## Revision history

- **r1 (BLOCKED)**: BOM `2026.06.00`→`2026.08.00` exige `compileSdk 37` (Compose 1.12.0; AAR metadata). Revertido limpio. BOM+SDK37 → 021.
- **r2 (STOP parcial)**: Room 2.8.4 VERDE (`assembleDebug` 2m24s + 6 tests migración, commit `38722a6`, queda). Lifecycle 2.11.0 / Nav 2.10.0 también exigen SDK 37 → revertido solo ese step. Coroutines 1.11.0 no apareció en el fallo pero se revirtió en bloque por atomicidad.
- **r3 (esta revisión)**: solo Coroutines `1.10.2`→`1.11.0` (x3). Lifecycle se queda íntegro en `2.10.0` (NO mezclar runtime-ktx 2.11 con hermanas 2.10 — consistencia del grupo; todo Lifecycle va junto a 021).

## Why this matters

Room 2.8.4 ya landed y verificado. Coroutines 1.11.0 es pura Kotlin/JVM con compatibilidad binaria declarada con 1.10.2 y sin requisito SDK conocido: último valor seguro extraíble en SDK 36. Cierra 020 en verde.

## Current state

- En el worktree ya existe `38722a6 chore: sube Room a 2.8.4` (NO re-aplicar; el drift check lo confirma).
- `gradle/libs.versions.toml` pendiente r3 (bc708cc + Room):
```toml
composeBom = "2026.06.00"   # SE QUEDA (→021 con SDK 37)
navigationCompose = "2.9.8" # SE QUEDA (→021)
lifecycle* = "2.10.0"       # SE QUEDAN los 3 (→021 juntos)
activityCompose = "1.13.0"  # intacto
room* = "2.8.4"             # YA APLICADO (x4)
kotlinxCoroutinesTest = "1.10.2"     # → "1.11.0"
kotlinxCoroutinesAndroid = "1.10.2"  # → "1.11.0"
kotlinxCoroutinesCore = "1.10.2"     # → "1.11.0"
```
- `app/build.gradle.kts:11`: SDK 36 / target 36. Solo `android-36.1` instalado.

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Metadata+compile | `.\gradlew.bat :app:assembleDebug` | exit 0 (corre `checkDebugAarMetadata`) |
| Suite completa | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 (anota conteo total) |

## Scope

**In scope**:
- `gradle/libs.versions.toml` (SOLO las 3 líneas coroutines)
- `plans/README.md` (mark 020 DONE)

**Out of scope** (NO tocar): todo lo demás — `composeBom`, lifecycle, navigation, activity, room (ya), agp/kotlin/ksp/wrapper, SDK, `app/build.gradle.kts`, `app/src/**`, room3, secrets, docs.

## Git workflow

- Stay on `chore/updates-019-022`. Commit: `chore: sube coroutines a 1.11.0` + índice. No push/PR.

## Steps

### Step 1: Coroutines 1.10.2 → 1.11.0

1. Confirma `38722a6` presente (`git log --oneline -3`) y drift = solo Room.
2. Cambia las 3 líneas `kotlinxCoroutinesTest/Android/Core` → `"1.11.0"`.

**Verify**: `.\gradlew.bat :app:assembleDebug` → exit 0. Si falla en `checkDebugAarMetadata` pidiendo SDK/Kotlin nuevos → revierte (`git checkout -- gradle/libs.versions.toml`) y STOP (coroutines → 021, 020 cierra SOLO con Room — indícalo).

```bash
git add gradle/libs.versions.toml
git commit -m "chore: sube coroutines a 1.11.0"
```

### Step 2: Suite + índice

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` → exit 0 (conteo en NOTES). Marca 020 DONE en `plans/README.md`, commit. Diff final vs bc708cc en toml: Room x4 + Coroutines x3 (o solo Room si Step 1 paró).

## Done criteria

- [ ] `room*=2.8.4` y (`coroutines*=1.11.0` o STOP documentado con 020 cerrando en Room)
- [ ] `assembleDebug` + `testDebugUnitTest` exits 0
- [ ] Resto del catálogo intacto (BOM 06.00, lifecycle 2.10.0, nav 2.9.8); fila 020 DONE

## STOP conditions

- Coroutines exige algo fuera de scope → revierte, STOP, 020 cierra en Room (reporta explícitamente este desenlace).
- Suite rota tras 2 intentos → revierte y reporta.
- Reintentar BOM/lifecycle/nav/SDK → fuera de scope, para.

## Maintenance notes

- Generación SDK-37 completa (BOM + Lifecycle + Nav) vive en 021 Step 4.
- Revisor: `assembleDebug` verde por bump, no solo compile (lección r1).
