# Plan 008: README real + AGENTS.md para agentes

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- README.md AGENTS.md`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P2
- **Effort**: S
- **Risk**: LOW
- **Depends on**: none
- **Category**: dx
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

El `README.md` actual es la plantilla de AI Studio ("Run and deploy your AI Studio app", banner de `ai.google.dev`, link a `ai.studio/apps/21c01e...`) y no dice qué es Rolendario, cómo compilarlo ni cómo testearlo. Cada onboarding y cada agente executor pierde tiempo adivinando. Un README honesto + `AGENTS.md` con convenciones cierra fricción de una vez. Riesgo LOW (solo docs).

## Current state

- `README.md:1-20` hoy: banner AI Studio + "Prerequisites: Android Studio" + 5 pasos genéricos + `.env` con `GEMINI_API_KEY` (clave que el código actual NI usa tras el prune — ver plan 003; si 003 ya se aplicó, la mención a GEMINI sobra).
- Fuente de verdad del producto: `metadata.json`: nombre `Rolendario`, descripción "Calendario y gestión de turnos rotativos adaptativo para Costa Rica con calculadora de vacaciones, feriados de Costa Rica y días de pago." (OJO: vacaciones/pagos fueron eliminados en `0f5988b` — la descripción está parcialmente obsoleta; el README debe describir lo QUE HAY: calendario rotativo + feriados CR + etiquetas, sin prometer vacaciones/pagos).
- Hechos de build verificados en auditoría: AGP `9.2.1`, Kotlin `2.2.10`, `compileSdk/target 36`, `minSdk 24`, wrapper `gradlew`/`gradlew.bat`, prefs `turnosync_prefs`, DB `turnosync_database` v4→v5 (según planes 001/002), tests Robolectric sdk 36, sin CI ni lint.
- `docs/superpowers/{plans,specs}/2026-09-07-*.md` son specs históricas de pager/panel/today — NO reescribir; enlazar si aporta contexto.
- No existe `AGENTS.md`/`CLAUDE.md`.

## Commands you will need

| Purpose | Command | Expected on success |
|---------|---------|---------------------|
| Smoke docs | `.\gradlew.bat :app:compileDebugKotlin` (opcional) | exit 0 — prueba que los comandos documentados funcionan |
| Grep secretos | `grep -rni "AIza\|GEMINI_API_KEY=[^M]" README.md AGENTS.md` | vacío (sin ключи reales) |

No hay tests para docs; la verificación es lectura + un comando de humo.

## Scope

**In scope**:

- `README.md` (reescribir)
- `AGENTS.md` (crear en raíz)

**Out of scope** (NO tocar):

- `app/src/...`, `*.kts`, `*.toml`, `docs/superpowers/...`, `metadata.json`
- Prometer features eliminadas (vacaciones, eventos, sync GCal, pagos) como existentes
- Añadir screenshots/binarios al repo

## Git workflow

- Branch: `advisor/008-readme-agents`
- Commit: `docs: README real de Rolendario y AGENTS.md con convenciones`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Reescribir README.md

Estructura obligatoria (concisa, español, sin banner AI Studio):

1. `# Rolendario` + 2 líneas: calendario de turnos rotativos para CR (patrón trabajo/libres + fecha anclaje), feriados oficiales CR, etiquetas personalizables. Estado explícito: "Vacaciones, eventos, sync y pagos fueron retirados (2026-09) — ver git log `0f5988b`".
2. `## Requisitos`: Android Studio (indicar "probado con AGP 9.2.1 / Kotlin 2.2.10"), JDK 11+, emulador o dispositivo API 24+.
3. `## Cómo correr`: abrir en Android Studio / `.\gradlew.bat :app:assembleDebug` + instalar APK; nota `.env`/`GEMINI_API_KEY` SOLO si el código la usa (tras plan 003 normalmente NO — escribe "no se requiere clave" en ese caso; verifica con `grep -rn "GEMINI\|BuildConfig" app/src/main` antes de redactar).
4. `## Cómo verificar`: `.\gradlew.bat :app:testDebugUnitTest` (suite, incluye Robolectric sdk 36), `.\gradlew.bat :app:compileDebugKotlin`.
5. `## Dónde está cada cosa`: tabla 1 línea por `MainScreen/SettingsScreen/MainViewModel/ShiftCalculator/CRHolidayConfig/Room (AppDatabase/ShiftConfig/DAO)`.
6. `## Estado y deuda conocida`: 3-5 balas con links a `plans/README.md` (tests base, columnas pay, prune deps).

**Verify**: relee el README y marca cada comando copiable; ejecuta el de humo si es barato.

### Step 2: Crear AGENTS.md

Contenido obligatorio (breve, operativo para executors):

- Comandos canon (Windows + Unix), qué suite corre qué.
- Convenciones observadas: commits (`feat/fix/test/perf/chore/docs` + español/inglés breve según `git log`), Compose (tags de test estables, `tween(150)` panel / `tween(400)` nav, `remember` keys explícitas), Room (migraciones manuales + test en `AppDatabaseMigrationTest`), NO añadir Hilt/Koin, NO resucitar deps podadas (plan 003), planes en `plans/` con STOP conditions.
- Límites: no commitear `.env`/keystores, no usar `fallbackToDestructiveMigration`, no prometer features retiradas.
- Dónde NO mirar: `build/`, `.gradle/`, `docs/superpowers/` (histórico).

**Verify**: `grep -rni "AIza" README.md AGENTS.md` vacío; ambos archivos < 150 líneas.

## Test plan

- Sin tests de código. Verificación: tabla de comandos + checklist de lectura (un tercero entiende cómo compilar/testear sin preguntar).
- Patrón: ninguno existente; sigue el tono factual de `metadata.json` sin su parte obsoleta.

## Done criteria

- [ ] `README.md` sin banner AI Studio ni link `ai.studio/apps/...`
- [ ] Comandos de build/test del README ejecutan (al menos compile verificado)
- [ ] `AGENTS.md` existe con comandos + convenciones + límites
- [ ] Cero secretos en ambos; solo in-scope modificado; fila 008 DONE

## STOP conditions

- `grep GEMINI|BuildConfig app/src/main` contradice lo que ibas a escribir sobre `.env` (p.ej. el plan 003 no se aplicó y la clave SÍ se usa) → documenta la realidad encontrada, no la asumida; si es ambigua, para y pregunta.
- `metadata.json` vs código difieren en más features de las citadas (vacaciones/pagos) → no inventes alcance; describe solo lo verificado en `app/src/main` y cita la duda.
- Alguien ya creó `AGENTS.md`/`CLAUDE.md` en drift → no duplicar; extiende el existente y reporta.

## Maintenance notes

- Cada bump de AGP/Kotlin/BOM (plan 012) actualiza la sección Requisitos aquí.
- Revisor: comprobar que no se reintroducen promesas (vacaciones/pagos/sync) y que los comandos son copy-paste en Windows (repo Windows-first: `.\gradlew.bat` primero).
- `docs/superpowers/` queda como archivo histórico; el índice vivo es `plans/README.md`.
