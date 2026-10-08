# Rolendario

Calendario de turnos rotativos para Costa Rica: patrón trabajo/libres + fecha de anclaje, feriados oficiales de CR y etiquetas personalizables.
Estado: vacaciones, eventos, sincronización y pagos retirados (2026-09).

## Requisitos

- Android Studio con AGP 9.4.0, Gradle 9.6.0 y Kotlin 2.4.10.
- JDK 17 y dispositivo/emulador con API 24+.
- Toolchain actual: Compose BOM 2026.08.00, Room 2.8.4, `compileSdk`/`targetSdk` 37, `minSdk` 24.

## Cómo correr

1. Abrir el proyecto en Android Studio y dejar que sincronice Gradle.
2. Para usar la app en un teléfono o evaluar fluidez, compilar el APK optimizado:

```powershell
.\gradlew.bat :app:assemblePerformance
```

3. Instalar `app\build\outputs\apk\performance\app-performance.apk` resultante. Es una compilación no depurable con R8, firmada con la clave debug local para actualizar la instalación de desarrollo sin borrar datos. `assembleDebug` se reserva para depuración; `release` utiliza la firma de producción y también R8.
4. No se requiere clave: nada en `app/src/main` consume `GEMINI_API_KEY`/`BuildConfig`; el plugin secrets y `.env.example` se eliminaron en el plan 022 (verificado con `Get-ChildItem -Recurse -Path "app/src/main" -File | Select-String -Pattern "GEMINI|BuildConfig"` sin resultados).

## Cómo verificar

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
```

Suite: 82 pruebas verificadas con `:app:testDebugUnitTest` al aplicar las correcciones de gestos del plan 035 (2026-10-05).

Para repetir las mediciones de gestos en la ventana de la app, sin permisos de inyección sobre otras aplicaciones:

```powershell
.\gradlew.bat :app:assemblePerformance :app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance
adb install -r app/build/outputs/apk/performance/app-performance.apk
adb install -r app/build/outputs/apk/androidTest/performance/app-performance-androidTest.apk
adb shell am instrument -w -r com.aistudio.turnosync.kxtunv.test/com.example.CalendarGestureInstrumentation
```

La prueba calienta y verifica cada recorrido mediante el mes y la altura visibles; un gesto sin efecto hace fallar la ejecución. Emite `gesture_metrics` con `verifiedGestures`, percentiles de duración/layout, `overrunP95`, `deadlineMisses`, `budgetSource`, refresco observado y `droppedReports` (muestras perdidas). En API 31+ compara con el plazo real del fotograma; en API 24–30 declara el fallback por tasa de refresco. Mantener el teléfono desbloqueado, en disposición móvil, y no tocarlo durante la prueba. El panel se abre y se cierra deslizando; tocar la pestaña no lo abre.

El runner nativo vive en `app/src/androidTestPerformance/java`, separado de las pruebas AndroidX de debug. No usa `java.time` ni incluye las dependencias AndroidX de pruebas: las copias desugared y reducidas por separado pueden ocultar clases de la app y provocar errores de enlace al iniciar. Además verifica tres regresos por la flecha de Configuración (`settings_smoke`) y mantiene encendida únicamente su ventana mientras se ejecuta. Una ejecución válida debe terminar con `Verified gestures completed` y `INSTRUMENTATION_CODE: -1`; el código de salida del comando ADB por sí solo no demuestra éxito.

La compilación del benchmark no sustituye su ejecución en un dispositivo. El 2026-10-07 se verificaron 12 gestos horizontales, 12 verticales y tres regresos desde Configuración en un Redmi con API 36. Los plazos devueltos por FrameMetrics presentaron valores anómalos; no interpretar `deadlineMisses` como prueba de ausencia de tirones ni convertir los percentiles en FPS. Véanse los resultados y límites en `docs/auditoria-rendimiento-gestos-2026-10-05.md`; el plan 025 conserva pendiente la validación fiable de plazos y la comparación de rendimiento.

## Dónde está cada cosa

| Pieza | Ruta |
|---|---|
| Pantalla principal + split (`CalendarGrid`, `DayDetailPanel`, `DayPanelSection`, `CalendarLegend`, `MonthYearDialog`) | `app/src/main/java/com/example/ui/screens/` |
| Pantalla de ajustes (validación inline) | `.../ui/screens/SettingsScreen.kt` |
| Estado (`MainViewModel` + `Factory`, `referenceType` enum) | `.../ui/viewmodel/MainViewModel.kt` |
| Cálculo de turnos | `.../utils/ShiftCalculator.kt` |
| Feriados oficiales de CR | `.../utils/CRHolidayConfig.kt` |
| Persistencia Room (DB v5, migración 4→5 sin columnas de pago) | `.../data/database/AppDatabase.kt`, `.../data/entity/`, `.../data/dao/` |

## Deuda conocida

- `plans/` es untracked en `main`: el índice de deuda vive en el árbol principal (ver índice en `plans/README.md`).
