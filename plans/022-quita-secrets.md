# Plan 022: Higiene remanentes (secrets + .env sin uso)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat bc708cc..HEAD -- build.gradle.kts app/build.gradle.kts gradle/libs.versions.toml .env.example`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P3
- **Effort**: S
- **Risk**: MED (toca build; pero sin uso en código, revertible)
- **Depends on**: plans/021-toolchain.md (hacer SOBRE toolchain estable; si 021 está BLOCKED, se puede hacer sobre 020 avisando en el commit)
- **Category**: tech-debt
- **Planned at**: commit `bc708cc`, 2026-09-08

## Why this matters

El plugin `secrets` + `.env`/`.env.example` (`GEMINI_API_KEY`) es remanente sin consumo: `grep GEMINI|BuildConfig` en `app/src/main` devuelve 0 (verificado en recon). Mantenerlo confunde (parece que hay IA/pagos) y ensancha el grafo. Quitarlo deja el build mínimo y consistente con `AGENTS.md` (no resucitar Gemini/pagos).

## Current state

- `build.gradle.kts:2-8`:
```kotlin
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.roborazzi) apply false
  alias(libs.plugins.secrets) apply false
}
```
- `app/build.gradle.kts:1-7` + `:59-62`:
```kotlin
alias(libs.plugins.secrets)
...
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}
```
- `gradle/libs.versions.toml:27,70`: `secretsGradlePlugin = "2.0.1"` y `secrets = { id = "com.google.android.libraries.mapsplatform.secrets-gradle-plugin", ... }`.
- `.env.example:1-5` define `GEMINI_API_KEY=MY_GEMINI_API_KEY`. `.gitignore` + `AGENTS.md:30` prohíben commitear `.env`/keys reales.
- `app/src/main` no importa `BuildConfig` ni `Secrets` (grep 0 resultados 2026-09-08).

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |
| Assemble | `.\gradlew.bat :app:assembleDebug` | exit 0 |
| Uso | `findstr /S /I "GEMINI BuildConfig secrets" app\src\main\*.kt` o `Select-String -Pattern "GEMINI\|BuildConfig" -Path app/src/main -Recurse` | sin coincidencias |

## Scope

**In scope**:
- `build.gradle.kts` (quitar línea `secrets`)
- `app/build.gradle.kts` (quitar `alias(secrets)` + bloque `secrets {}`)
- `gradle/libs.versions.toml` (quitar `secretsGradlePlugin` + bloque `secrets` en `[plugins]`)
- Borrar `.env.example` (solo ese archivo; NO tocar `.env` si existiera en local — nunca commitear)

**Out of scope** (NO tocar):
- `app/src/**`, versiones de BOM/Room/Kotlin/AGP (020/021), `metadata.json` (019), `signingConfigs` release (`KEYSTORE_PATH/STORE_PASSWORD`), `docs/superpowers/**`
- Añadir sustituto de secretos, cifrado, `local.properties`, nuevas libs

## Git workflow

- Branch: `chore/022-quita-secrets`
- Commits: `chore: quita secrets-gradle-plugin sin uso` (kts+toml) · `chore: borra .env.example remanente` (si se borra separado).
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Confirma cero uso

Corre el grep de la tabla sobre `app/src/main`. Si hay ≥1 coincidencia (`GEMINI`, `BuildConfig`, `Secrets`) → STOP (el remanente sí se usa; reporta el archivo:línea).

**Verify**: 0 coincidencias antes de tocar build.

### Step 2: Quita el plugin del build

1. `build.gradle.kts`: borra la línea `alias(libs.plugins.secrets) apply false`.
2. `app/build.gradle.kts`: borra `alias(libs.plugins.secrets)` y el bloque:
```kotlin
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}
```
3. `gradle/libs.versions.toml`: borra `secretsGradlePlugin = "2.0.1"` y la entrada `secrets = {...}` en `[plugins]`.

**Verify**: `findstr /I "secrets" build.gradle.kts app/build.gradle.kts gradle/libs.versions.toml` → sin coincidencias.

```bash
git add build.gradle.kts app/build.gradle.kts gradle/libs.versions.toml
git commit -m "chore: quita secrets-gradle-plugin sin uso"
```

### Step 3: Borra .env.example + verifica build

1. `git rm .env.example` (si el reviewer prefiere conservarlo como plantilla, en su lugar vacíalo y documenta por qué en el commit — no improvises: si hay duda, STOP y pregunta).
2. `compileDebugKotlin` → exit 0. Si falla con `secrets ... not found` o `BuildConfig` → revierte y STOP (hay wiring oculto).

**Verify**: `testDebugUnitTest` + `assembleDebug` exits 0. `git status` solo muestra in-scope.

```bash
git add -A
git commit -m "chore: borra .env.example remanente"
```

## Test plan

- Sin tests nuevos. Red: compile + suite + assemble. Si la suite era verde en 020/021, debe seguir verde aquí (cambio solo de build).
- Patrón: prune revertible (como plan 003).

## Done criteria

- [ ] `grep -ri secrets *.kts *.toml` (raíz + app) vacío; sin bloque `secrets{}`
- [ ] `.env.example` borrado (o vaciado justificado); ningún `.env`/`.jks`/key real commiteado
- [ ] `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug` exits 0; fila 022 DONE

## STOP conditions

- Aparece uso real de `GEMINI/BuildConfig/secrets` en `app/src/main` → para y reporta (no es remanente).
- El build falla pidiendo el plugin tras quitarlo → revierte y reporta el log.
- Tentación de aprovechar para subir versiones o tocar `signingConfigs`/keys → fuera de scope, para.
- Duda sobre borrar vs conservar `.env.example` como plantilla → para y pregunta al reviewer en vez de adivinar.

## Maintenance notes

- Desde aquí, añadir un secreto real exige plan propio (dónde vive, quién lo lee, cómo se testea sin commitear).
- Revisor: `git diff --stat` debe ser solo kts/toml + delete `.env.example`; cero cambios en `app/src`.
- `README.md:22` (línea `.env.example es remanente`) debe actualizarse al cerrar este plan si 019 ya landed.
