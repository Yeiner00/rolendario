# Plan 021: Toolchain mayor + SDK 37 + BOM (Kotlin/AGP/Gradle/JDK/SDK/BOM) — r2

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat bc708cc..HEAD -- gradle/libs.versions.toml gradle/wrapper/gradle-wrapper.properties app/build.gradle.kts gradle.properties settings.gradle.kts`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P2
- **Effort**: L
- **Risk**: HIGH
- **Depends on**: plans/020-safe-bumps.md r2 (aplicar DESPUÉS; este plan asume Room 2.8.4/Lifecycle 2.11/Nav 2.10/Coroutines 1.11 ya aplicados)
- **Category**: migration
- **Planned at**: commit `bc708cc`, 2026-09-08, revisado r2 (absorbe BOM + SDK 37 tras BLOCK de 020-r1)

## Revision history

- **r2**: el BLOCK de 020-r1 demostró que BOM `2026.08.00` (Compose `1.12.0`) exige `compileSdk 37` — inseparables. Este plan absorbe ambos: toolchain primero, SDK 37 + BOM al final. Si SDK 37 no se puede instalar/verificar en el entorno → STOP y el BOM se queda en `2026.06.00` (estado estable aceptable).

## Why this matters

Kotlin `2.2.10` sin soporte desde dic-2025 (latest `2.2.21`); latest estable `2.4.10` (14-jul-2026). AGP `9.2.1` dos minors atrás de `9.4.0` (01-sep-2026, requiere Gradle `9.6.0` + JDK `17`, soporta API 37). Además el BLOCK de 020-r1 exige `compileSdk/targetSdk 36`→`37` + BOM `2026.06.00`→`2026.08.00` juntos (Compose 1.12.0 pide SDK 37). Es HIGH porque toca compilador + plugin + wrapper + `sourceCompatibility` + SDK + BOM a la vez; el Step 4 (SDK+BOM) es separable: si falla, los Steps 1-3 siguen valiendo.

## Current state

- `gradle/libs.versions.toml:2,11,13`: `agp="9.2.1"`, `kotlin="2.2.10"`, `googleDevtoolsKsp="2.3.5"`. KSP ≥2.3.0 está desacoplado de Kotlin (sirve para 2.2.* y newer); se mantiene salvo que el build pida más.
- `gradle/wrapper/gradle-wrapper.properties:5`: `gradle-9.4.1-bin.zip` + `distributionSha256Sum=2ab2958...`. AGP 9.2 exige Gradle ≥9.4.1 (OK hoy); AGP 9.4 exige Gradle `9.6.0`.
- `app/build.gradle.kts:41-45`:
```kotlin
compileOptions {
  sourceCompatibility = JavaVersion.VERSION_11
  targetCompatibility = JavaVersion.VERSION_11
  isCoreLibraryDesugaringEnabled = true
}
```
AGP 9.4 exige JDK 17 mínimo. Hay que subir a `VERSION_17`.
- `settings.gradle.kts:15`: `foojay-resolver-convention 1.0.0` (sigue válido para toolchain).
- `gradle.properties:9,20-21`: `jvmargs=-Xmx4g`, `caching=true`, `configuration-cache=true` — mantener.
- Matriz verificada 2026-09-08: Kotlin `2.4.10` + AGP `9.4.0` + Gradle `9.6.0` + JDK 17 es la combinación estable documentada. No usar alpha/rc.

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 |
| Assemble | `.\gradlew.bat :app:assembleDebug` | exit 0 |
| Wrapper verify | `.\gradlew.bat --version` | Gradle 9.6.0, JVM 17 |

## Scope

**In scope**:
- `gradle/libs.versions.toml` (`kotlin`→`2.4.10`, `agp`→`9.4.0`, `composeBom`→`2026.08.00` SOLO en Step 4 con SDK 37; `ksp` solo si el build lo exige con evidencia)
- `gradle/wrapper/gradle-wrapper.properties` (`9.4.1`→`9.6.0` + sha256 oficial)
- `app/build.gradle.kts`: `source/targetCompatibility 11→17`; `compileSdk/targetSdk 36`→`37` SOLO en Step 4 (y `jvmTarget` si el plugin lo exige — documentar)
- `gradle.properties` SOLO si el daemon/JDK lo exige
- Instalar plataforma SDK 37 vía sdkmanager (entorno, no se commitea)

**Out of scope** (NO tocar):
- Room/Lifecycle/Nav/Coroutines (plan 020 r2, ya aplicado)
- Migrar a `room3`, quitar `secrets` (plan 022), `minSdk 24`, `app/src` salvo adaptación mínima de compilador, nuevas libs, `docs/superpowers/**`

## Git workflow

- Branch: `chore/021-toolchain` (en ejecución aislada actual: quedarse en `chore/updates-019-022`, commits llevan la identidad)
- Commits: `chore: sube Kotlin a 2.4.10` · `chore: sube AGP a 9.4.0 + Gradle 9.6.0 + JDK 17` · `chore: sube SDK a 37 + BOM a 2026.08.00`. Si hay adaptación API: `fix: adapta a Kotlin 2.4/AGP 9.4/SDK 37` separado.
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Confirma 020-r2 aplicado

1. `findstr "2.8.4" gradle/libs.versions.toml` → 4 coincidencias (Room, commit 38722a6 de 020). `findstr "2026.06.00" gradle/libs.versions.toml` → 1 coincidencia (BOM aún sin subir: correcto). Lifecycle debe seguir en `2.10.0` y Nav en `2.9.8`; Coroutines puede estar en `1.10.2` o `1.11.0` según cierre 020-r3 (ambos valen — 021 no depende de ello). Si Room no está en 2.8.4 → STOP (aplica 020 primero).
2. `.\gradlew.bat :app:assembleDebug` verde en base (usa assemble, no solo compile — lección 020-r1: valida AAR metadata). Si la base ya está roja → STOP y reporta.

**Verify**: base verde antes de tocar toolchain.

### Step 2: Kotlin 2.2.10 → 2.4.10

1. Cambia `kotlin = "2.2.10"` → `"2.4.10"` en `[versions]`. No toques `googleDevtoolsKsp` aún.
2. Corre compile. KSP 2.3.5 (KSP2, desacoplado) debe seguir sirviendo; si el build pide KSP mayor con error explícito, anótalo y pasa al STOP de KSP (no lo subas a ciegas).

**Verify**: `compileDebugKotlin` exit 0 o error citable de KSP/Compose-compiler.

```bash
git add gradle/libs.versions.toml
git commit -m "chore: sube Kotlin a 2.4.10"
```

### Step 3: AGP 9.4.0 + Gradle 9.6.0 + JDK 17 (atómico)

1. `gradle/libs.versions.toml`: `agp = "9.2.1"` → `"9.4.0"`.
2. Wrapper: actualiza `distributionUrl` a `gradle-9.6.0-bin.zip` y `distributionSha256Sum` al sha256 oficial de `services.gradle.org/distributions/`. Cita la URL en el commit. Si el sha no coincide al descargar → STOP.
3. `app/build.gradle.kts`: `VERSION_11` → `VERSION_17` (source + target). Mantén `isCoreLibraryDesugaringEnabled = true`.
4. Asegura JDK 17: usa el jbr de Android Studio (`$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`) que ya es ≥17; no instales JDKs fuera de eso sin reportar.

**Verify**: `.\gradlew.bat --version` → Gradle 9.6.0 + JVM 17. `compileDebugKotlin` → exit 0.

```bash
git add gradle/libs.versions.toml gradle/wrapper/gradle-wrapper.properties app/build.gradle.kts
git commit -m "chore: sube AGP a 9.4.0 + Gradle 9.6.0 + JDK 17"
```

### Step 4: SDK 37 + BOM 2026.08.00 (separable)

Solo después de Steps 1-3 verdes:

1. Instala la plataforma: `sdkmanager "platforms;android-37"` (o el id exacto que liste `sdkmanager --list | findstr 37`). Si no hay red/SDK disponible o el id no existe → STOP parcial: deja Steps 1-3 commiteados, reporta SDK+BOM pendientes (estado estable: toolchain nueva + BOM 2026.06.00, que compila contra SDK 36 — verifica con `assembleDebug` antes de parar).
2. `app/build.gradle.kts`: `compileSdk release(36){minorApiLevel=1}` → release `37` (misma forma; ajusta `minorApiLevel` solo si AGP 9.4 lo exige con error explícito); `targetSdk = 36` → `37`. `minSdk` se queda en 24.
3. `gradle/libs.versions.toml`: `composeBom = "2026.06.00"` → `"2026.08.00"`, `lifecycleRuntimeKtx/lifecycleViewmodelCompose/lifecycleRuntimeCompose` → `"2.11.0"`, `navigationCompose` → `"2.10.0"` (los tres exigen SDK 37 — probado en 020-r1/r2, por eso viajan juntos aquí). Coroutines → `"1.11.0"` SOLO si 020-r3 no lo hizo (si ya está en 1.11.0, skip).
4. Adapta SOLO lo que el compilador/SDK pidan (candidatos: pager, `AnchoredDraggableState`, cambios de comportamiento SDK 37 como edge-to-edge si el build/test los señala — documenta cada uno; si un cambio de comportamiento exige rediseño UI → STOP, revierte este step y reporta).

**Verify**: `assembleDebug` → exit 0 (valida la AAR metadata que tumbó 020-r1) + `testDebugUnitTest` → exit 0.

```bash
git add gradle/libs.versions.toml app/build.gradle.kts
git commit -m "chore: sube SDK a 37 + BOM/lifecycle/nav a generación 37"
```

### Step 5: Suite + assemble + índice

**Verify**: `testDebugUnitTest` exit 0 (anota conteo) + `assembleDebug` exit 0. Marca 021 DONE en `plans/README.md`. `git diff --stat` muestra solo in-scope.

## Test plan

- Sin tests nuevos: la red es compile + suite completa + assemble. Si screenshots Roborazzi cambian por toolchain (raro), trátalo como en 020 (diff adjunto; >10 pantallas → STOP).
- Patrón: bumps toolchain atómicos revertibles, 020 primero.

## Done criteria

- [ ] `kotlin=2.4.10`, `agp=9.4.0`, wrapper `9.6.0` con sha oficial, `JavaVersion 17`
- [ ] Si Step 4 aplicado: `compileSdk/targetSdk=37`, `composeBom=2026.08.00`, `lifecycle*=2.11.0`, `navigation=2.10.0` (+ coroutines 1.11.0); si STOP parcial: generación 36 intacta con `assembleDebug` verde (anotado en NOTES e índice)
- [ ] `--version` confirma Gradle 9.6.0/JVM17; `testDebugUnitTest`, `assembleDebug` exits 0
- [ ] Sin Room3/secrets/nuevas libs en el diff; fila 021 DONE (o BLOCKED-parcial con Steps 1-3 DONE si Step 4 paró)

## STOP conditions

- 020-r2 no aplicado o base (assemble) roja → para.
- KSP 2.3.5 incompatible con Kotlin 2.4.10 con error explícito → para y reporta el mensaje; no subas KSP sin matriz.
- SDK 37 no instalable (sin red, sin id `platforms;android-37`, licencia) → STOP parcial: conserva Steps 1-3, verifica `assembleDebug` verde sin Step 4, reporta pendiente.
- SDK 37 exige rediseño (comportamiento/edge-to-edge que rompe UI o tests masivamente) → revierte Step 4 y reporta; Steps 1-3 quedan.
- >3 errores API o suite rota tras 2 intentos en cualquier step → revierte ese step y reporta.
- Tentación de aprovechar para Room3 o quitar secrets → fuera de scope, para.

## Maintenance notes

- Desde aquí, toolchain (Kotlin/AGP/Gradle/JDK) se sube junta y en commit dedicado, nunca mezclada con bumps de librerías.
- Revisor: exigir que el commit del wrapper cite la URL + sha oficial y que `--version` esté pegado en la descripción.
- `README.md` debe actualizar AGP/Kotlin/JDK si este plan cambia alguno (coordinar con 019).
