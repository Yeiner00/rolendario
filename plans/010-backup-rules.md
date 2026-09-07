# Plan 010: Backup rules explícitas (prefs + DB)

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat 0f5988b..HEAD -- app/src/main/AndroidManifest.xml app/src/main/res/xml/backup_rules.xml app/src/main/res/xml/data_extraction_rules.xml`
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

El Manifest declara `allowBackup="true"` + reglas de ejemplo TODO comentadas (`backup_rules.xml:1-13`, `data_extraction_rules.xml:7-12` con `TODO: Use <include> and <exclude>`). En la práctica, `turnosync_prefs` + `turnosync_database` se respaldan a la nube por defecto sin decisión explícita. Para esta app (config local sin PII sensible) el riesgo es bajo, pero "por defecto" no es una decisión: hay que declarar qué se respalda (SÍ: prefs+DB para no perder el rol al cambiar de móvil) y excluir basura (cachés). Cambio declarativo de 20 líneas.

## Current state

- `AndroidManifest.xml:5-6`: `android:allowBackup="true"`, `android:dataExtractionRules="@xml/data_extraction_rules"`, `android:fullBackupContent="@xml/backup_rules"`.
- `backup_rules.xml` — todo comentado (sample). `data_extraction_rules.xml` — `cloud-backup` con TODO comentado, `device-transfer` comentado.
- Datos reales a gobernar: `SharedPreferences "turnosync_prefs"` (`MainViewModel.kt:16`), DB Room `"turnosync_database"` (`AppDatabase.kt:25`). Sin PII, sin tokens (verificado: `GEMINI_API_KEY` no se consume en `app/src/main` tras prune; si el drift check muestra lo contrario, ver STOP).
- Sin tests de backup (no se añaden aquí; la verificación es `aapt`/lint + inspección).

## Commands you will need

| Purpose | Command (Windows / Unix) | Expected on success |
|---------|--------------------------|---------------------|
| Compile+merge manifest | `.\gradlew.bat :app:assembleDebug` | exit 0 |
| Lint (si existe) | `.\gradlew.bat :app:lintDebug` | exit 0 o "task not found" documentado |

## Scope

**In scope**:

- `app/src/main/res/xml/backup_rules.xml` (reglas API <31)
- `app/src/main/res/xml/data_extraction_rules.xml` (API 31+: cloud-backup + device-transfer)
- `app/src/main/AndroidManifest.xml` SOLO si hay que ajustar un atributo (no cambiar `allowBackup` a false sin confirmación — ver pasos)

**Out of scope** (NO tocar):

- `MainActivity.kt`, ViewModel, Room, cifrado (EncryptedSharedPreferences sería otro plan si hiciera falta — no hace falta aquí)
- Excluir prefs/DB del backup (perdería el rol del usuario al cambiar de móvil — contrario al objetivo)

## Git workflow

- Branch: `advisor/010-backup-rules`
- Commit: `chore: declara backup de prefs+DB y excluye caches`
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Declarar includes (prefs + DB) y excludes (cache)

`backup_rules.xml` (full-backup, API <31):
```xml
<full-backup-content>
    <include domain="sharedpref" path="turnosync_prefs.xml"/>
    <include domain="database" path="turnosync_database"/>
    <include domain="database" path="turnosync_database-wal"/>
    <include domain="database" path="turnosync_database-shm"/>
    <exclude domain="file" path="coil_cache/"/>
    <exclude domain="cache" path="."/>
    <exclude domain="code_cache" path="."/>
</full-backup-content>
```
Ajusta nombres exactos de fichero a lo observado (`turnosync_prefs.xml` es el nombre que SharedPreferences genera; si el merge falla, usa `path="."` para sharedpref y documenta por qué).

`data_extraction_rules.xml` (API 31+): mismos includes en `<cloud-backup>` y `<device-transfer>`; sin TODOs.

**Verify**: `assembleDebug` verde y manifest merger sin warnings sobre backup.

### Step 2: Verificar que no se respalda nada sensible

Corre `grep -rni "AIza\|api_key\|token\|password" app/src/main --include=*.xml --include=*.kt` → debe estar vacío (o solo `GEMINI_API_KEY` en comentarios/docs, nunca un valor). Confirma que `debug.keystore*` no está en `app/src/main/res`.

**Verify**: grep vacío + `assembleDebug` verde.

## Test plan

- Sin tests unitarios (cambio declarativo). Verificación: build verde + inspección del merged manifest (`app/build/intermediates/merged_manifest/debug/AndroidManifest.xml` contiene las reglas) + grep del paso 2.
- Si `lintDebug` existe y señala backup, adjunta su salida en el commit.

## Done criteria

- [ ] Ambos XML sin TODOs/samples comentados; includes de prefs+DB explícitos; excludes de cache
- [ ] `assembleDebug` exits 0; merged manifest referencia las reglas
- [ ] Grep de secretos vacío; solo in-scope; fila 010 DONE

## STOP conditions

- El nombre real del fichero de prefs/DB difiere (`turnosync_prefs.xml` no matchea y el backup test manual lo demuestra) → usa el nombre real observado; si no lo puedes observar, para y reporta en vez de adivinar paths.
- `GEMINI_API_KEY` SÍ se consume en `app/src/main` (drift: el prune no se aplicó) → para; respaldar prefs con una clave API dentro cambia el análisis — reporta.
- `lintDebug` exige `android:allowBackup` distinto o `dataExtractionRules` con sintaxis nueva en AGP 9.2.1 → sigue el mensaje de lint; si pide rediseño mayor, para y reporta.

## Maintenance notes

- Si se añade DataStore/otro fichero con estado de usuario, añadir su `<include>` aquí en el mismo commit.
- Revisor: comprobar que NO se excluyó la DB "por privacidad" (sería perder el rol al migrar de móvil) y que los excludes solo cubren caches.
- Privacidad: esta app no guarda PII; si algún día guarda datos sensibles, este archivo es el primero a revisar.
