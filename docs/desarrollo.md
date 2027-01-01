# Guía técnica de Rolendario

[Volver a la portada](../README.md) · [English](development.md)

Rolendario es una aplicación Android sin conexión, construida con Kotlin,
Jetpack Compose y Room. No requiere cuentas, servidores ni claves de API.

## Compilar

Abre el proyecto en Android Studio y sincroniza Gradle. Se necesita el SDK de
Android 37.1 y un JDK 21 de JetBrains para el daemon de Gradle; las fuentes usan
compatibilidad Java 17. El dispositivo debe tener Android 7.0 (API 24) o posterior.
Las versiones de plugins y bibliotecas se declaran en `gradle/libs.versions.toml`.

En PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
```

El APK de depuración se genera en
`app/build/outputs/apk/debug/app-debug.apk`.

Para una compilación local optimizada con R8:

```powershell
.\gradlew.bat :app:assemblePerformance
adb install -r app/build/outputs/apk/performance/app-performance.apk
```

La variante `performance` usa la firma debug local y conserva los datos al
actualizar una instalación con la misma firma. La variante `release` usa una
clave de producción indicada mediante `KEYSTORE_PATH`, `STORE_PASSWORD` y
`KEY_PASSWORD`, con alias `upload`. Las claves y contraseñas se mantienen fuera
del repositorio.

## Verificar

```powershell
.\scripts\Validate-Project.ps1 -Offline -IncludePerformance
```

El script fuerza la suite completa y comprueba compilación, APK debug, lint y
ambos APKs de rendimiento. Guarda los resultados bajo `.build-outputs/` y no
instala la app. Omite `-Offline` si faltan dependencias en la caché.

También se pueden ejecutar las tareas por separado:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:lintDebug
```

GitHub Actions (`.github/workflows/android.yml`) ejecuta la compilación, las
pruebas unitarias y lint en cada push y pull request; los informes quedan como
artefacto `informes` de cada ejecución.

Las pruebas cubren persistencia, esquema de la base de datos, turnos, notas,
avisos y regresiones de interfaz. La base de datos parte de la versión 1; cualquier
cambio de entidades debe subir la versión, exportar su esquema y añadir una
migración probada que conserve los datos.

## Publicar una versión en GitHub

1. Actualiza `versionName` y `versionCode` en `app/build.gradle.kts`. Añade al principio de [CHANGELOG.md](../CHANGELOG.md) una sección como `## 2.3` con las novedades en español e inglés. Usa títulos de nivel 3 para separar idiomas.
2. Desde la raíz, comprueba las notas con `python scripts/release_notes.py v2.3`. Sustituye 2.3 por la versión real. Confirma los cambios y súbelos a `main`.
3. En el commit que quieras publicar, crea y sube únicamente su etiqueta, por ejemplo `git tag -a v2.3 -m "Rolendario 2.3"` y `git push origin v2.3`.

Al subir una etiqueta estable `vX.Y` o `vX.Y.Z`, el flujo Android publica las notas tras superar compilación, pruebas y lint. Si falta la entrada, está vacía o duplicada, o la versión no coincide, la publicación se detiene. Las publicaciones existentes se conservan. Google Play y los binarios firmados se gestionan por separado.

## Añadir las fechas de pago de un año

Las fechas están en `app/src/main/java/io/github/yeiner00/rolendario/utils/PayDayConfig.kt`,
un bloque `payYear(...)` por año. Copia el último bloque, cambia el año y escribe las
fechas publicadas: `quincenas(MES, primera, segunda)` para cada mes y `pay(...)` para
el salario escolar y el aguinaldo. `PayDayConfigTest` falla si falta alguna quincena,
si hay fechas repetidas o de otro año.

## Actualizar los feriados

Los feriados nacionales de cada país están en
`app/src/main/java/io/github/yeiner00/rolendario/utils/HolidayTables.kt`, generado por
`scripts/generate_holidays.py` con [python-holidays](https://github.com/vacanza/holidays)
(MIT). Se regenera una vez al año, junto con las fechas de pago, para recoger feriados
nuevos o trasladados por decreto:

```powershell
python -m venv .venv-holidays
.venv-holidays\Scripts\python -m pip install -r scripts/holidays-requirements.txt
.venv-holidays\Scripts\python scripts/generate_holidays.py
```

Para subir de versión la biblioteca, cambia `scripts/holidays-requirements.txt`. Revisa
el diff de `HolidayTables.kt` antes de publicar: `HolidaysTest` compara Costa Rica con
el cálculo anterior de la app. La licencia de la biblioteca se copia a
`assets/licenses/holidays.txt`.

## Medir gestos en un dispositivo

```powershell
.\gradlew.bat :app:assemblePerformance :app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance
adb install -r app/build/outputs/apk/performance/app-performance.apk
adb install -r app/build/outputs/apk/androidTest/performance/app-performance-androidTest.apk
.\scripts\Measure-CalendarGestures.ps1 -Serial <serial-ADB>
```

Mantén el teléfono desbloqueado y sin interacción durante la medición. Una
instrumentación correcta termina con `Verified gestures completed` e
`INSTRUMENTATION_CODE: -1`. Los scripts `Validate-CalendarTrace.ps1` y las consultas
SQL de `scripts/` permiten comprobar y analizar FrameTimeline en API 31+.
Las trazas y los logs son locales. Compilar y superar pruebas no demuestra una
mejora de FPS; esa conclusión requiere mediciones comparables en el dispositivo.

Los directorios `.build-outputs/`, `.gradle/`, `.kotlin/`, `build/` y `app/build/`
son resultados locales regenerables y se pueden eliminar con Gradle detenido.
Los APK, trazas, informes de asistentes y claves de firma no se versionan.

## Recursos y estructura

- `app/src/main/`: aplicación, recursos, permisos y licencia de los símbolos.
- `app/src/test/`: pruebas unitarias y de interfaz con Robolectric.
- `app/src/sharedTest/` y `app/src/androidTestPerformance/`: medición de gestos.
- `app/schemas/`: esquemas Room exportados por versión.
- `gradle/`, `gradlew` y `gradlew.bat`: versiones y wrapper de compilación.
- `scripts/`: validación, medición y mantenimiento del icono.
- `docs/`: sitio web que publica GitHub Pages desde `main`. La página en español es
  `index.html` y la versión en inglés `en/index.html`; comparten `web/`. Al cambiar
  un texto, actualiza las dos.

Los iconos de interfaz son recursos locales; su [procedencia y licencia](material-symbols.md)
están documentadas. Los diez iconos WebP del launcher se derivan de sus
VectorDrawable mediante `scripts/regenerate-launcher-icons.cjs`. Con Node y
`sharp` disponibles, `node scripts/regenerate-launcher-icons.cjs --check` los
valida sin escribir; sin `--check` los regenera. `ROLENDARIO_SHARP_MODULE` permite
indicar la ruta a una instalación existente de `sharp`.
