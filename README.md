# Rolendario

Calendario de turnos rotativos para Costa Rica: patrón trabajo/libres + fecha de anclaje, feriados oficiales de CR y etiquetas personalizables.
Estado: vacaciones, eventos, sincronización y pagos retirados (2026-09).

## Requisitos

- Android Studio con AGP 9.2.1 y Kotlin 2.2.10.
- JDK 11+ y dispositivo/emulador con API 24+.
- Toolchain actual: Compose BOM 2026.06.00, Room 2.7.0, `compileSdk`/`targetSdk` 36, `minSdk` 24.

## Cómo correr

1. Abrir el proyecto en Android Studio y dejar que sincronice Gradle.
2. Ejecutar en un emulador o dispositivo físico, o compilar el APK debug:

```powershell
.\gradlew.bat :app:assembleDebug
```

3. Instalar `app\build\outputs\apk\debug\app-debug.apk` resultante.
4. No se requiere clave: nada en `app/src/main` consume `GEMINI_API_KEY` (verificado con `Get-ChildItem -Recurse -Path "app/src/main" -File | Select-String -Pattern "GEMINI|BuildConfig"` sin resultados). `.env.example` es un remanente sin uso.

## Cómo verificar

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
```

Suite: ver con `:app:testDebugUnitTest` (línea base 38 en main; planes 018/020/021 la amplían).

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

- `metadata.json` aún promete vacaciones, pagos y Gemini que el código ya no tiene (ver índice en `plans/README.md`).
- `.env.example` y el plugin `secrets` son remanentes sin consumo en `app/src/main` (ver índice en `plans/README.md`).
- Compose BOM 2026.06.00 documentado como versión actual; bumps pendientes (ver índice en `plans/README.md`).
- `plans/` es untracked en `main`: el índice de deuda vive en el árbol principal (ver índice en `plans/README.md`).
