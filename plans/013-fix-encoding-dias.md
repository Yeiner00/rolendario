# Plan 013: Fix doble-UTF8 en días (Mié/Sáb se ven con símbolos)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise.
>
> **Drift check (run first)**: `git diff --stat HEAD -- app/src/main/java/com/example/ui/screens/CalendarGrid.kt`
> Si el archivo ya cambió respecto a lo descrito en "Current state", compara
> antes de proceder; on mismatch, STOP.

## Status

- **Priority**: P1
- **Effort**: S
- **Risk**: LOW (solo bytes de texto, sin cambio de lógica)
- **Depends on**: —
- **Category**: fix
- **Planned at**: commit actual, 2026-09-08

## Why this matters

Cabecera del calendario muestra "MiÃ©" y "SÃ¡b" en vez de "Mié"/"Sáb".
Causa raíz: 6 archivos tienen UTF-8 doblemente codificado (secuencia
`C3 83 C2 xx` en vez de `C3 xx`). Solo fallan los días con tilde
(Mié, Sáb); Lun/Mar/Jue/Vie (ASCII) se ven bien. `CRHolidayConfig.kt`
está limpio y sirve de referencia de encoding correcto.

## Current state

- `CalendarGrid.kt:75`: `listOf("Dom", "Lun", "Mar", "MiÃ©", "Jue", "Vie", "SÃ¡b")`
  bytes reales `C3 83 C2 A9` (doble-UTF8 de `é`=`C3 A9`).
- Mismo patrón en comentarios/strings: `42Ã—luminance` (debe ser `42×`),
  `"Ver detalle del dÃ­a"`, `"DÃ­a ..."`, y en `MainScreen.kt` (12),
  `SettingsScreen.kt` (11), `DayPanelSection.kt` (4),
  `MonthYearDialog.kt` (2), `MainScreenCalendarStabilityTest.kt` (6).
- Verificado por scan binario: solo patrón `C3 83`, cero `C3 82`.

## Scope

**In scope (AUTORIZA tocar `app/src` solo estos 6 archivos, solo fix de encoding)**:

- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt`
- `app/src/main/java/com/example/ui/screens/MainScreen.kt`
- `app/src/main/java/com/example/ui/screens/SettingsScreen.kt`
- `app/src/main/java/com/example/ui/screens/DayPanelSection.kt`
- `app/src/main/java/com/example/ui/screens/MonthYearDialog.kt`
- `app/src/test/java/com/example/ui/screens/MainScreenCalendarStabilityTest.kt`

**Out of scope (NO tocar)**:

- `*.kts`, `*.toml`, resto de `app/src`, keystores, `.env`
- `fallbackToDestructiveMigration`, nuevas features, refactors
- Renombrar tags de tests para "arreglar" fallos

## Git workflow

- Branch: actual (no crear rama nueva para este fix mínimo)
- Commits: uno solo `fix: corrige doble-UTF8 en días Mié/Sáb`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Fix binario (reemplazo `C3 83 C2 xx` → `C3 xx`)

Fix a nivel bytes, NO reescribir a mano (evita recorromper):

```powershell
# para cada archivo in-scope: reemplaza secuencia 195,131,194,xx → 195,xx
```

**Verify**: re-scan `C3_83=0` en los 6 archivos; `Read` de
`CalendarGrid.kt:75` muestra `listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")`.

### Step 2: Suite

**Verify**: `.\gradlew.bat :app:testDebugUnitTest` exit 0 (38 pruebas).
Si Gradle no disponible en el entorno, al menos `compileDebugKotlin` verde
y diff solo toca tildes/comentarios (`git diff` sin cambios de lógica).

## Test plan

- Sin tests nuevos: fix solo de encoding, la red es la suite existente.
- Chequeo manual: cabecera semanal Mié/Sáb sin símbolos; panel detalle
  "miércoles"/"sábado" vía `localeCR` ya era correcto (no tocado).

## Done criteria

- [ ] 6 archivos con `C3_83=0`; `CalendarGrid.kt:75` con `Mié`/`Sáb` correctos
- [ ] `testDebugUnitTest` (o `compileDebugKotlin` si no hay entorno) verde
- [ ] `git diff` solo muestra tildes/`×` restaurados, cero lógica

## STOP conditions

- El scan encuentra `C3 82` o secuencias de 3 bytes (emoji/—) → para; el
  reemplazo simple no cubre ese caso, reporta antes de tocar.
- `git diff` tras el fix muestra cambios fuera de tildes/comentarios
  (lógica, firmas, tags de test) → revierte y reporta.
- >1 fallo en suite tras el fix → revierte y reporta (encoding no debía
  romper lógica).
- Petición de ampliar alcance (otros archivos, features, BOM) → para;
  este plan solo autoriza los 6 archivos listados.
