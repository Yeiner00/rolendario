# Plan 019: Sincronizar docs (README + índice + metadata sin promesas falsas)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat bc708cc..HEAD -- README.md plans/README.md metadata.json`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P2
- **Effort**: S
- **Risk**: LOW
- **Depends on**: none
- **Category**: docs
- **Planned at**: commit `bc708cc`, 2026-09-08

## Why this matters

`README.md` dice BOM `2024.09.00` pero el catálogo ya está en `2026.06.00` (plan 012 DONE). `plans/README.md` no lista el plan 018 existente. `metadata.json` promete vacaciones/pagos/Gemini retirados. Esto confunde al próximo executor y al reviewer. Este plan deja los docs consistentes sin tocar build ni código.

## Current state

- `README.md:8-10` hoy:
```md
- Android Studio con AGP 9.2.1 y Kotlin 2.2.10.
- JDK 11+ y dispositivo/emulador con API 24+.
- Toolchain actual: Compose BOM 2024.09.00, Room 2.7.0, `compileSdk`/`targetSdk` 36, `minSdk` 24.
```
Real en `gradle/libs.versions.toml:2,11,12,15-18`: `agp="9.2.1"`, `kotlin="2.2.10"`, `composeBom="2026.06.00"`, `room*=2.7.0`. El README está desfasado solo en el BOM.
- `README.md:33`: `Suite actual: 38 pruebas unitarias` — pero el plan 018 dice 49 tests verdes (y 58 con pay-days). El número exacto cambia con 018; no fijar un número falso: redactar como `ver `:app:testDebugUnitTest`` o actualizar al conteo que la suite reporte al ejecutar (ver pasos).
- `plans/README.md:10-28` lista hasta 017; en disco existe `plans/018-pay-days.md` (untracked, ver `git status`). Falta su fila.
- `metadata.json:1-6` hoy:
```json
{
  "name": "Rolendario",
  "description": "Calendario y gestión de turnos rotativos adaptativo para Costa Rica con calculadora de vacaciones, feriados de Costa Rica y días de pago.",
  "requestFramePermissions": [],
  "majorCapabilities": ["MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"]
}
```
`AGENTS.md:33` prohíbe prometer features retiradas (vacaciones, eventos, sync, pagos, Gemini). La descripción y la capability violan eso.

- Convención de commits (de `git log --oneline -10`): `docs: ...`, `fix: ...`, `feat: ...`, una sola área por commit. Este plan usa `docs:`.

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Drift | `git diff --stat bc708cc..HEAD -- README.md plans/README.md metadata.json` | vacío o solo cambios esperados |
| Checks | `findstr /C:"2024.09.00" README.md` | sin coincidencias tras el fix |
| Checks | `findstr /C:"018" plans/README.md` | 1+ coincidencias tras el fix |
| Suite (solo para contar, no para cambiar código) | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 (requiere `JAVA_HOME` jbr + `ANDROID_HOME` según AGENTS.md) |

## Scope

**In scope** (los únicos archivos a modificar):
- `README.md` (línea de toolchain + línea de suite si es necesario)
- `plans/README.md` (añadir fila 018 + filas 019-022)
- `metadata.json` (descripción + capabilities)

**Out of scope** (NO tocar):
- `app/src/**`, `*.kts`, `*.toml`, `.env*`, `gradle/wrapper/*`
- Números de versión del catálogo (eso es plan 020/021)
- Borrar `secrets` o `.env.example` (eso es plan 022)
- `docs/superpowers/**` (histórico según AGENTS.md)

## Git workflow

- Branch: `docs/019-sync-docs`
- Commits: `docs: sincroniza README/BOM e índice` · `docs: metadata sin promesas retiradas`. Una sola área por commit.
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: README toolchain (BOM real)

Edita `README.md:10` — reemplazo exacto:
```md
- Toolchain actual: Compose BOM 2024.09.00, Room 2.7.0, `compileSdk`/`targetSdk` 36, `minSdk` 24.
```
por:
```md
- Toolchain actual: Compose BOM 2026.06.00, Room 2.7.0, `compileSdk`/`targetSdk` 36, `minSdk` 24.
```
No cambies AGP/Kotlin (siguen en 9.2.1/2.2.10 hasta el plan 021).

**Verify**: `findstr /C:"2024.09.00" README.md` → sin coincidencias. `findstr /C:"2026.06.00" README.md` → 1 coincidencia.

### Step 2: README suite (sin número falso)

Si `README.md:33` sigue diciendo `38 pruebas`, cámbialo a texto que no se desfase:
```md
Suite: ver con `:app:testDebugUnitTest` (línea base 38 en main; plan 018 añade 9 + 1 perf al aplicarse).
```
Si al correr la suite obtienes el conteo exacto en esta rama, puedes fijarlo, pero cita el comando en el commit. No inventes el número.

**Verify**: `findstr /C:"38 pruebas unitarias" README.md` → sin coincidencias (o con conteo verificado).

### Step 3: Índice plans/README.md

Añade las filas que faltan (018 DONE + 019-022 TODO) manteniendo el formato de tabla existente. Fila 018:
```md
| 018 | Días de pago Activos 2026 (badge ₡ + tarjeta + leyenda) | P1 | S | — | DONE |
```
Filas 019-022 (títulos exactos de cada plan). Actualiza `Generated by...` solo si el formato lo exige; no reescribas el histórico ni los rejected.

**Verify**: `findstr /C:"| 018" plans/README.md` → 1 coincidencia. `findstr /C:"| 019" plans/README.md` → 1 coincidencia (y 020/021/022).

### Step 4: metadata.json sin promesas retiradas

Reemplaza `metadata.json` por:
```json
{
  "name": "Rolendario",
  "description": "Calendario de turnos rotativos para Costa Rica: patrón trabajo/libres + fecha de anclaje y feriados oficiales de CR.",
  "requestFramePermissions": [],
  "majorCapabilities": []
}
```
Sin vacaciones, sin pagos calculados, sin Gemini. No añadas permisos ni capabilities.

**Verify**: `findstr /I "vacaciones Gemini pago" metadata.json` → sin coincidencias (nota: "pago" aparece en plan 018 como display estático, pero la metadata no debe prometerlo como feature).

### Step 5: Commit

```bash
git add README.md plans/README.md metadata.json
git commit -m "docs: sincroniza README/BOM e índice"
```
Si separaste metadata en commit propio, usa `docs: metadata sin promesas retiradas`.

**Verify**: `git status --short --branch` → solo la rama `docs/019-sync-docs` + los 3 archivos (más los planes 019-022 untracked del advisor, que no commiteas aquí).

## Test plan

- Sin tests nuevos (docs). La red es `grep`/`findstr` del cuadro + `git diff --stat` mostrando solo in-scope.
- Patrón: cambio docs atómico revertible.

## Done criteria

- [ ] `findstr /C:"2024.09.00" README.md` vacío; BOM documentado = `2026.06.00`
- [ ] `plans/README.md` lista 018 DONE y 019-022 TODO
- [ ] `metadata.json` sin `vacaciones/pagos/Gemini` ni `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`
- [ ] `git status` sin archivos fuera de in-scope; fila 019 DONE

## STOP conditions

- El excerpt de `README.md:8-10` o `metadata.json` no coincide (drift) → para y reporta.
- La suite para contar falla y no es por entorno (JAVA_HOME/ANDROID_HOME) → no bloquees docs por ello; deja el texto genérico del Step 2 y reporta el conteo pendiente.
- Cualquier paso exige tocar `*.kts`, `*.toml` o `app/src` → para (eso es 020/021/022, no aquí).

## Maintenance notes

- Desde aquí, cada bump actualiza su línea de `README.md` en el mismo commit (lo exigía el plan 012 y se incumplió).
- Revisor: comprobar que la metadata no reintroduce promesas retiradas por `AGENTS.md:33`.
- `plans/` es untracked en `main`: el índice vive en el árbol principal; no mover a `docs/superpowers/`.
