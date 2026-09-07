# Plan 011: Higiene de debug.keystore.base64 commiteado

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- .gitignore debug.keystore.base64 app/build.gradle.kts`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P3
- **Effort**: S
- **Risk**: LOW
- **Depends on**: none
- **Category**: security
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

La raíz del repo contiene `debug.keystore.base64` (3556 bytes, commiteado) mientras `.gitignore` ignora `debug.keystore` pero NO `*.base64`. Un debug keystore no firma release ni protege nada crítico, pero commitearlo permite suplantar builds debug y confunde (¿es secreto o no?). Higiene de una línea: ignorarlo + documentar rotación genera-cero-riesgo. Se hace separado del código para no mezclar.

## Current state

- Raíz: `debug.keystore.base64` existe y está trackeado (verificado `Test-Path` True). `.gitignore:20-21` tiene `debug.keystore` pero no `debug.keystore.base64` ni `*.base64`. `my-upload-key.jks` NO existe en el repo (bien); `app/build.gradle.kts:23-31` lee firma release de `KEYSTORE_PATH`/`STORE_PASSWORD`/`KEY_PASSWORD` (env) con fallback a `my-upload-key.jks` local (bien — nada commiteado).
- `.env` ignorado (bien), `.env.example` con placeholder (bien). Sin valores de claves en el repo (verificado en auditoría).
- Convención: este repo NO rota secretos en código; el fix aquí es git-higiene, no revocación de producción.

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Ver untrack | `git status --short` | muestra el estado |
| Ver historia | `git log --oneline -- debug.keystore.base64` | lista commits que lo tocaron |

No requiere compilación (cambio de git-higiene + docs). Si tocas `app/build.gradle.kts` (no previsto), añade `compileDebugKotlin` verde.

## Scope

**In scope**:

- `.gitignore` (añadir `debug.keystore.base64` y `*.jks` si falta)
- `debug.keystore.base64` (untrack vía `git rm --cached`, NO borrar el fichero local de un plumazo — ver pasos)
- `README.md` o `AGENTS.md` (1-2 líneas documentando de dónde sale el debug keystore en CI)

**Out of scope** (NO tocar):

- `app/src/...`, versiones, firmas release, `KEYSTORE_PATH`/`STORE_PASSWORD` (producción intacta)
- Reescribir historia (`filter-branch`/`BFG`) — prohibido en este plan
- Rotar la upload key real (no está comprometida; el debug keystore no la afecta)

## Git workflow

- Branch: `advisor/011-keystore-higiene`
- Commit: `chore: deja de trackear debug.keystore.base64 y lo ignora`
- Do NOT push ni abrir PR salvo indicación. NO reescribas historia publicada.

## Steps

### Step 1: Confirmar que es solo debug y des-trackear sin borrar local

1. Decodifica el header SIN exponer contenido: confirma que es un JKS de debug (alias `androiddebugkey`, validez estándar). NO copies el contenido a ningún plan/issue/log.
2. Ejecuta `git rm --cached debug.keystore.base64` (mantiene tu copia local, deja de trackearlo). Añade a `.gitignore`: `debug.keystore.base64` (y `*.jks` si no está).
3. En `AGENTS.md` (plan 008; si aún no existe, en `README.md`): 2 líneas — "El debug keystore se genera local/CI (`debug.keystore.base64` NO se commitea; se provee por variable de entorno en CI)".

**Verify**: `git status --short` muestra `D debug.keystore.base64` (staged delete) + `M .gitignore`; el fichero SIGUE existiendo en disco (`Test-Path` True).

### Step 2: Verificar que debug build no depende del fichero commiteado

Pregunta a responder con evidencia: ¿algún workflow/CI/script referencia `debug.keystore.base64` del repo? Busca `grep -rn "debug.keystore" --include="*.yml" --include="*.yaml" --include="*.gradle*" --include="*.kts" .` (excluyendo `build/`). En esta auditoría no hay `.github/` ni CI — documenta "sin consumidores en el repo" si el grep está vacío.

**Verify**: grep vacío (o lista de consumidores citados en el commit si los hay — en ese caso STOP, ver abajo).

## Test plan

- Sin tests de código. Verificación: comandos de la tabla + `git status` esperado + `assembleDebug` opcional para confirmar que el build debug no necesitaba el fichero trackeado.

## Done criteria

- [ ] `git ls-files | grep debug.keystore.base64` vacío (ya no trackeado)
- [ ] `.gitignore` cubre `debug.keystore.base64`
- [ ] Documentado de dónde sale el debug keystore (README o AGENTS, 1-2 líneas)
- [ ] Cero valores de secretos en planes/commits; fila 011 DONE

## STOP conditions

- El grep encuentra un workflow que DECODIFICA `debug.keystore.base64` del repo en CI (consumidor real) → NO lo des-trackees sin migrar primero el secreto a variable de entorno; para y reporta el consumidor.
- `app/build.gradle.kts` firma DEBUG con ese fichero (no es el caso hoy — solo release usa env) → para; el plan cambia de alcance.
- Alguien exige reescribir historia para "borrarlo del pasado" → fuera de scope; un debug keystore quemado se ROTA (generar uno nuevo), no se reescribe historia pública. Repórtalo.

## Maintenance notes

- Regenerar debug keystore cuando se dude: `keytool -genkeypair -alias androiddebugkey ...` o dejar que AGP lo regenere borrando el local; nunca commitearlo de nuevo.
- Revisor: comprobar que el commit NO incluye el contenido decodificado y que `.gitignore` cubre también futuros `*.jks`.
- La upload key de release (`my-upload-key.jks` + `STORE_PASSWORD`) NUNCA entra al repo; este plan no la toca.
