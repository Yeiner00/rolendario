# Plan 003: Podar dependencias sin uso (Retrofit/Moshi/OkHttp/Firebase…)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/build.gradle.kts gradle/libs.versions.toml app/src/main`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: S
- **Risk**: LOW
- **Depends on**: none
- **Category**: tech-debt
- **Planned at**: commit `0f5988b`, 2026-09-07

## Why this matters

`app/build.gradle.kts` declara red completa (Retrofit, Moshi + codegen KSP, OkHttp, logging-interceptor, firebase-bom) que NINGÚN archivo de `app/src/main` importa (búsqueda de `import.*retrofit|moshi|okhttp|firebase|coil|datastore` devuelve cero). Pagamos tiempo de configuración, grafo KSP y ruido de Dependabot por nada. Podarlas es pura ganancia y deja el plan 012 (bump BOM) sobre una base pequeña.

## Current state

- `app/build.gradle.kts:60-115` hoy declara (extracto):
```kotlin
// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  ...
  implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.retrofit)
  ...
  "ksp"(libs.moshi.kotlin.codegen)
}
```
Las líneas comentadas (`accompanist`, `camera*`, `datastore`, `coil`, `firebase.ai`, `play.services.location`) también son deuda: el comentario dice "fácil añadir después", pero git ya guarda historia; deben borrarse.
- `gradle/libs.versions.toml` tiene las versiones huérfanas: `retrofit`, `converterMoshi`, `moshiKotlin`, `moshiKotlinCodegen`, `okhttp`, `loggingInterceptor`, `firebaseBom`, `firebase-ai`, más las comentadas (`coilCompose`, `accompanistPermissions`, `camera*`, `playServicesLocation`, `datastorePreferences`).
- Evidencia de no-uso: `grep import.*(retrofit|moshi|okhttp|firebase|coil|datastore|location|camera|accompanist) app/src/main` → 0 resultados (verificado en auditoría). KSP solo procesa `room-compiler` de forma útil; `moshi-codegen` no tiene ningún `@JsonClass` que procesar.
- Convención: catálogo versionado en `gradle/libs.versions.toml`, alias `libs.*` en build. Secreto `GEMINI_API_KEY` vía secrets-plugin — no se toca.

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` / `./gradlew :app:compileDebugKotlin` | exit 0 |
| Unit tests | `.\gradlew.bat :app:testDebugUnitTest` | exit 0, BUILD SUCCESSFUL |
| Assemble debug | `.\gradlew.bat :app:assembleDebug` | exit 0, APK generado |

## Scope

**In scope**:

- `app/build.gradle.kts` (quitar deps sin uso + líneas comentadas + comentario "Some unused dependencies…")
- `gradle/libs.versions.toml` (quitar versiones/librerías huérfanas listadas abajo)

**Out of scope** (NO tocar):

- `app/src/...` — cero cambios de código
- `firebase-bom` SI se usa en algún flavor no visible — verificar primero (ver STOP); si aparece uso, excluirlo del prune y reportar
- Bump de versiones restantes (plan 012), `secrets` plugin, `room`, `navigation`, `coroutines`, `desugar`, `roborazzi/robolectric` (los tests los necesitan)

## Git workflow

- Branch: `advisor/003-podar-dependencias`
- Commit: `chore: poda dependencias de red sin uso (retrofit/moshi/okhttp/firebase-bom)` (uno solo, atómico para revertir fácil)
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Verificar no-uso (no saltar)

Corre estas dos búsquedas y confirma 0 resultados en `app/src/main` antes de borrar nada:

```
grep -rn "retrofit\|moshi\|okhttp\|firebase\|coil\|datastore\|accompanist" app/src/main --include=*.kt -i
grep -rn "JsonClass\|@Json\|Retrofit\.Builder\|OkHttpClient" app/src --include=*.kt
```

Guarda la salida (vacía) en el mensaje de commit o en un comentario del PR manual.

**Verify**: ambas búsquedas vacías. Si ALGUNA devuelve uso real → STOP (ver abajo).

### Step 2: Podar app/build.gradle.kts

Quita estas líneas `implementation`/`ksp` y TODAS las líneas comentadas `// implementation(...)`:

- `implementation(platform(libs.firebase.bom))`
- `implementation(libs.converter.moshi)`, `implementation(libs.moshi.kotlin)`, `"ksp"(libs.moshi.kotlin.codegen)`
- `implementation(libs.okhttp)`, `implementation(libs.logging.interceptor)`, `implementation(libs.retrofit)`
- Todas las `// implementation(...)` comentadas + el comentario de cabecera `// Some unused dependencies are commented out...` (3 líneas).

Mantén: desugar, compose-bom, activity-compose, icons, material3, ui*, foundation, preview, core-ktx, lifecycle*, navigation-compose, room-ktx/runtime, coroutines, junit/robolectric/roborazzi test deps, `ksp(room.compiler)`, compose tooling.

**Verify**: `.\gradlew.bat :app:compileDebugKotlin` → BUILD SUCCESSFUL.

### Step 3: Podar gradle/libs.versions.toml

Quita del `[versions]`: `retrofit`, `converterMoshi`, `moshiKotlin`, `moshiKotlinCodegen`, `okhttp`, `loggingInterceptor`, `firebaseBom`, y SOLO si nada restante las referencia: `coilCompose`, `accompanistPermissions`, `camera*` (5), `playServicesLocation`, `datastorePreferences`. Quita sus entradas en `[libraries]` (`retrofit`, `converter-moshi`, `moshi-kotlin`, `moshi-kotlin-codegen`, `okhttp`, `logging-interceptor`, `firebase-bom`, `firebase-ai`, y las huérfanas comentadas si quedan). NO quites `desugar_jdk_libs`, `secretsGradlePlugin`, `roborazzi`, `robolectric`.

**Verify**: `.\gradlew.bat :app:assembleDebug` + `.\gradlew.bat :app:testDebugUnitTest` → ambos BUILD SUCCESSFUL.

## Test plan

- Sin tests nuevos (cambio de build). La suite existente (`testDebugUnitTest`) + `assembleDebug` son la red.
- Patrón: ninguno; cambio mecánico reversible en un commit.

## Done criteria

- [ ] `grep -ri "retrofit\|moshi\|okhttp\|firebase" app/build.gradle.kts` vacío (salvo menciones en comentarios eliminados)
- [ ] `compileDebugKotlin`, `assembleDebug`, `testDebugUnitTest` exits 0
- [ ] `git status` solo los 2 archivos in-scope
- [ ] `plans/README.md` fila 003 DONE

## STOP conditions

- El paso 1 encuentra un import real (p.ej. `FirebaseAI` usado en un flavor o `BuildConfig` de secrets) → para y cita `file:line`; no borres esa dep.
- `assembleDebug` falla por una dependencia transitiva que sí necesitaba `firebase-bom`/`okhttp` (p.ej. Room o Navigation la piden) → revierte el hunk correspondiente y reporta.
- KSP falla tras quitar `moshi-codegen` (no debería; si falla, el proyecto lo referenciaba en otro módulo) → para y reporta el log.

## Maintenance notes

- Para re-añadir red en el futuro: añadir SOLO `retrofit+okhttp+moshi` juntos con un `@JsonClass` real que lo justifique; no resucitar el bloque comentado.
- Revisor: comprobar que el diff es SOLO borrado (sin bumps oportunistas) y que el APK debug sigue instalando.
- Siguiente: plan 012 (bump BOM) asume este prune ya aplicado.
