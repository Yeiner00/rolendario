# Plan 012: Bump Compose BOM + limpieza final del catálogo

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- gradle/libs.versions.toml app/build.gradle.kts`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P3
- **Effort**: M
- **Risk**: MED
- **Depends on**: plans/003-podar-dependencias.md (aplicar DESPUÉS del prune)
- **Category**: migration
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

El catálogo está desbalanceado: AGP `9.2.1` + Kotlin `2.2.10` (punteros, 2026) conviven con Compose BOM `2024.09.00` (sep-2024, 2 años) y `accompanist-permissions 0.37.3` (proyecto archivado, migrado a androidx). Tras el prune (plan 003) el grafo es pequeño; subir el BOM a una versión 2026 compatible con Kotlin 2.2.x elimina incompatibilidades latentes de compilador Compose y quita el último vestigio deprecated. Riesgo MED porque un BOM mayor puede mover APIs de Material3/pager.

## Current state

- `gradle/libs.versions.toml` hoy (post-003; si 003 no está aplicado, APLÍCALO primero):
```toml
composeBom = "2024.09.00"
kotlin = "2.2.10"
agp = "9.2.1"
navigationCompose = "2.8.9"
lifecycleRuntimeKtx = "2.8.7" / activityCompose = "1.10.1"
roomRuntime/RoomKtx/RoomCompiler = "2.7.0"
```
`accompanistPermissions = "0.37.3"` solo referenciado por líneas comentadas (plan 003 las borra).
- Uso real de Compose en código: `HorizontalPager`/`rememberPagerState` (`MainScreen.kt:225,255`), `AnchoredDraggableState` (`:116-125`), Material3 (`TopAppBar`, `Card`, `DatePickerDialog` de framework). Sin Accompanist en `app/src/main` (cero imports).
- Convención: versiones en `[versions]`, un bump = un commit revertible. Sin lockfile.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| UI+unit tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 (toda la suite, incl. Roborazzi/Robolectric) |
| Assemble | `.\gradlew.bat :app:assembleDebug` | exit 0 |

## Scope

**In scope**:

- `gradle/libs.versions.toml` (BOM + acompañamientos compatibles: navigation, lifecycle, activity; quitar `accompanist*` si el prune lo dejó)
- `app/build.gradle.kts` SOLO si un bump exige cambio de API (p.ej. `composeOptions`/`kotlinCompilerExtensionVersion` — documentar)
- Adaptaciones mínimas en `app/src/main` SI una API cambió de firma (p.ej. pager o `AnchoredDraggableState`)

**Out of scope** (NO tocar):

- AGP/Kotlin/Room (se quedan en 9.2.1/2.2.10/2.7.0 en este plan)
- Reintroducir deps podadas, nuevas librerías, `firebase`, red
- `docs/superpowers/...`, `plans/` distintos a este

## Git workflow

- Branch: `advisor/012-bump-bom`
- Commits: uno por bump (`chore: sube Compose BOM a 2026.xx.xx`); si hay adaptación de API, commit separado `fix: adapta pager a BOM nuevo`.
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Elegir el BOM objetivo compatible con Kotlin 2.2.10

1. Confirma que el plan 003 está aplicado (`grep -c retrofit app/build.gradle.kts` → 0). Si no, STOP.
2. Consulta la tabla oficial (Compose BOM ↔ Kotlin/AGP) y elige el BOM estable 2026 más reciente compatible con Kotlin `2.2.10` y AGP `9.2.1` (a fecha del plan: familia BOM `2026.0x.xx`; NO uses alpha/rc salvo que el estable exija Kotlin mayor). Anota la versión elegida y la fuente en el mensaje de commit.
3. Actualiza SOLO `composeBom` + (`navigationCompose`, `lifecycle*`, `activityCompose`) a las versiones que ese BOM declara compatibles. Quita `accompanistPermissions` (+ su librería) si queda resto del prune.

**Verify**: `compileDebugKotlin` verde al primer intento o con un solo ajuste menor. Si hay >3 errores de API → STOP (BOM demasiado nuevo; baja un escalón).

### Step 2: Adaptar APIs si cambiaron (mínimo)

Los candidatos conocidos: `rememberPagerState(initialPage, pageCount)` signature, `AnchoredDraggableState` constructor (`positionalThreshold/velocityThreshold` lambdas), `TopAppBarDefaults.topAppBarColors`, `ModalBottomSheet` si existiera (no existe). Adapta SOLO lo que el compilador pida, preservando comportamiento (`tween(150)` panel, `tween(400)` nav, `beyondViewportPageCount = 0`, tags).

**Verify**: `compileDebugKotlin` + `testDebugUnitTest` verdes, incl. los 6 de `MainScreenCalendarStabilityTest` (swipe/drag son los que un BOM roto rompería primero).

### Step 3: Suite + smoke

**Verify**: `assembleDebug` + suite completa verdes. `git diff --stat` muestra mayoritariamente `libs.versions.toml` (+ adaptations mínimas).

## Test plan

- Sin tests nuevos: la red es la suite completa existente (unit + Robolectric UI + Roborazzi screenshots). Si un screenshot Roborazzi cambia por el BOM (1-2px), adjunta el diff en el commit y decide: aceptar goldens nuevos SOLO si el cambio es cosmético del framework, nunca para ocultar regresión.
- Patrón: bump atómico revertible.

## Done criteria

- [ ] BOM ≥ 2026 estable compatible con Kotlin 2.2.10; `accompanist*` eliminado del catálogo
- [ ] `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug` exits 0
- [ ] `git diff` sin reintroducción de deps podadas; fila 012 DONE

## STOP conditions

- El plan 003 no está aplicado → para; este plan lo asume.
- El BOM objetivo exige subir Kotlin/AGP (incompatible) → para y reporta la matriz; no escales el alcance a un bump de toolchain.
- >3 errores de API o fallos en tests de estabilidad tras dos intentos de adaptación → revierte al BOM anterior y reporta (el salto es demasiado grande; proponer escalonarlo).
- Roborazzi reporta diffs masivos (>10 pantallas) → para; no actualices goldens a ciegas.

## Maintenance notes

- Desde aquí, bumps de BOM se hacen trimestrales en un commit dedicado con esta misma red (suite + screenshots).
- Revisor: comprobar que el commit cita la fuente de compatibilidad y que no se coló ningún bump oportunista (Room, AGP) en el mismo diff.
- `README.md` (plan 008) debe actualizar su línea de versiones si este plan cambia alguna.
