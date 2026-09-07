# AGENTS.md — Rolendario

Guía operativa para agentes. Español, breve, sin secretos.

## Comandos canon (Windows primero)

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:assembleDebug
```

Suite actual: 38 pruebas vía `:app:testDebugUnitTest`. No hay `push`; el reviewer integra.

## Convenciones

- Commits: `feat/` `fix/` `test/` `perf/` `chore/` `docs` (una sola área por commit).
- Tests con nombres/tags estables; no renombrar tags para "arreglar" un fallo.
- Animación: tween 150 ms en panel, 400 ms en navegación.
- `remember` siempre con keys explícitas.
- Room: migraciones manuales + test de migración; DB actual v5.
- Sin Hilt/Koin (`MainViewModel.Factory` manual).
- Sin resucitar dependencias podadas: Retrofit, Moshi, OkHttp, Firebase.
- Planes de trabajo en `plans/` con STOP conditions; ante un STOP, parar y reportar.

## Límites

- No commitear `.env`, keystores (`.jks`) ni claves de API.
- `debug.keystore[.base64]` se genera local/CI, NO se commitea; en CI se provee por variable de entorno.
- No `fallbackToDestructiveMigration`.
- No prometer features retiradas: vacaciones, eventos, sync con calendario, pagos, Gemini.
- No tocar `app/src`, `*.kts`, `*.toml` salvo que el plan lo autorice.

## Dónde NO mirar

- `build/`, `.gradle/` (generados).
- `docs/superpowers/` (histórico).
- `plans/` es untracked en `main`; leer el índice del árbol principal.
