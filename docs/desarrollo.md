# Guía técnica de Rolendario

[Volver a la portada](../README.md)

Calendario de turnos rotativos para Costa Rica: patrón trabajo/libres + fecha de anclaje, feriados oficiales de CR y etiquetas personalizables.
Vacaciones, eventos y sincronización retirados (2026-09). Se conservan marcadores de días de pago definidos para 2026; no cubren otros años ni gestionan pagos.

En teléfono, al subir el panel del nivel medio al superior, el mes se recoge
hasta mostrar solo la semana del día seleccionado. Al bajarlo reaparece el mes
completo; la transición sigue el dedo y conserva los colores y marcadores.
El bloque continuo de trabajo o libres seleccionado recibe un contorno de 0,35 dp
hacia dentro, con el color del otro período del tema. En días fuera del mes se usa
el color del período que contraste con su fondo gris. Hoy y selección recuperan
los marcos originales del tema: 2 dp para hoy y 3 dp para el día seleccionado,
con prioridad de selección si coinciden. Las celdas conservan su tamaño.

La cabecera reúne mes y año con una letra ligeramente menor. La acción «HOY»
aparece centrada antes del menú únicamente cuando se muestra otro mes; al tocarla
se vuelve al mes y al día actuales. Los nombres completos caben también en
ventanas estrechas mediante ajuste del texto al espacio disponible.

El detalle de cada día reúne la fecha sin año y «+ Agregar» en una misma cabecera,
que permanece visible al desplazar las notas. Permite agregar varias notas locales;
toca una nota para editarla o eliminarla. Sus tarjetas tienen un fondo tenue según
el tema, texto principal definido y hora secundaria más suave. Sirve para registrar
días pasados y dejar notas futuras. Los avisos fijos de feriado y salario aparecen antes de tus notas;
sus tarjetas y el botón Agregar comparten el mismo redondeado.
«Avisarme» permite elegir una hora futura para una notificación,
con permiso solicitado al guardar. Android puede retrasar estos avisos según sus
restricciones de batería; no son alarmas exactas. Los avisos pendientes se recuperan
tras reiniciar, actualizar o volver a abrir la app, incluidos los vencidos mientras
el teléfono estaba apagado. La migración Room 6→7 conserva el patrón y las etiquetas.
Los días con notas muestran un cuadrado violeta sin borde en la esquina superior izquierda;
desaparece al eliminar la última nota de esa fecha.
El botón de tres puntos verticales abre el menú «Más opciones»; desde
«Rol», «Etiquetas» y «Temas» se abren ventanas independientes. Cada ventana
permite Guardar o Cancelar; atrás y tocar fuera descartan los cambios pendientes.
Rol pide días trabajados, días libres y el próximo inicio de trabajo: el primer
día de un bloque trabajado, suficiente para cualquier ciclo regular trabajo/libres.
Los patrones existentes conservan sus fechas al convertir el anclaje al abrir.
«Temas» abre un selector con muestras de color y siete estilos: Marino y oro
(predeterminado), Azul y plata, Rojo y plata, Blanco naval, Perla y dorado,
Crema y dorado y Carbón y oro. La actualización empieza con Marino y oro;
después recuerda el tema que elijas al volver a abrir la app. Todos usan colores
planos, sin imágenes ni ondas, también en ajustes y diálogos.

«Acerca de Rolendario» muestra el nombre, la versión de la compilación y el
enlace al proyecto en GitHub. Los diálogos de notas, Rol, Etiquetas, Temas y
Acerca de usan un desvanecimiento de entrada de 120 ms y salida de 90 ms,
respetando el movimiento reducido del sistema.

## Requisitos

- Android Studio con AGP 9.4.0, Gradle 9.6.0 y Kotlin 2.4.10.
- Daemon Gradle con JDK JetBrains 21 (declarado en `gradle/gradle-daemon-jvm.properties`), compatibilidad de fuentes Java 17 y dispositivo/emulador con API 24+.
- Toolchain actual: Compose BOM 2026.08.00, Room 2.8.4, `compileSdk`/`targetSdk` 37, `minSdk` 24.
- Calendario único con ajustes en diálogos y borradores guardables; símbolos Material locales con [procedencia y licencia](material-symbols.md). El panel usa `AnchoredDraggableDefaults.flingBehavior`, snap de 150 ms y umbral de velocidad oficial de 125 dp/s.

## Cómo correr

1. Abrir el proyecto en Android Studio y dejar que sincronice Gradle.
2. Para usar la app en un teléfono o evaluar fluidez, compilar el APK optimizado:

```powershell
.\gradlew.bat :app:assemblePerformance
```

3. Instalar `app\build\outputs\apk\performance\app-performance.apk` resultante. Es una compilación no depurable con R8, firmada con la clave debug local para actualizar la instalación de desarrollo sin borrar datos. `assembleDebug` se reserva para depuración; `release` utiliza la firma de producción y también R8.
4. No se requiere clave de API. El plugin secrets y `.env.example` se eliminaron en el plan 022. `BuildConfig` se habilita únicamente para mostrar `VERSION_NAME` en «Acerca de Rolendario».

## Cómo verificar

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
```

Suite verificada en la fase 4 del plan 038 (2026-10-19): **121 pruebas correctas, sin exclusiones**. Se retiraron ejemplos/captura de plantilla y tests de un algoritmo sin uso; se añadieron casos de validación de dominio y coherencia de la caché. Incluye guardado/restauración, fecha actual, rama ancha, diálogo mes/año, semántica accesible y límites WORK/FREE. Los tests de utils con nombres históricos de rendimiento comprueban resultados repetibles; no miden FPS.

Validación posterior del [plan 040](../plans/040-modernizacion-simbolos-navegacion-panel.md): **126/126 pruebas correctas, sin exclusiones**, con tres regresiones nuevas de navegación/restauración y dos de arrastre/movimiento reducido; debug y lint correctos (0 errores, los mismos cuatro avisos no bloqueantes).
Ambos APKs optimizados compilan con R8. La versión nueva se instaló conservando datos: dos ejecuciones físicas verificaron 60 gestos y seis regresos desde Configuración, con FrameTimeline completo. Los recuentos de presentación varían ampliamente; no se afirma mejora de FPS. El perfil causal continúa en 025.

Para forzar toda la suite, generar debug/lint y comprobar los APKs optimizados:

```powershell
.\scripts\Validate-Project.ps1 -Offline -IncludePerformance
```

El script imprime la carpeta de evidencia bajo `.build-outputs/` y conserva logs, conteo real y reportes de lint. Omitir `-Offline` si faltan artefactos en la caché; no instala APKs. No hay que excluir capturas: la plantilla y Roborazzi se retiraron.

El icono del launcher es el calendario carbón, marfil y dorado elegido en el
plan 053, con seis casillas alternadas. Las capas vectoriales separan el fondo
del símbolo para las máscaras adaptativas y el icono monocromo de Android.

Los fallbacks del launcher se derivan de los VectorDrawable existentes mediante `scripts/regenerate-launcher-icons.cjs`. Con Node y sharp ya disponibles, `node scripts/regenerate-launcher-icons.cjs --check` decodifica y valida los diez recursos sin escribir; sin `--check` los regenera. `ROLENDARIO_SHARP_MODULE` permite indicar la ruta a un sharp instalado. El script es una herramienta de mantenimiento y no añade dependencias a la app.

Para repetir las mediciones de gestos en la ventana de la app, sin permisos de inyección sobre otras aplicaciones:

```powershell
.\gradlew.bat :app:assemblePerformance :app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance
adb install -r app/build/outputs/apk/performance/app-performance.apk
adb install -r app/build/outputs/apk/androidTest/performance/app-performance-androidTest.apk
adb shell am instrument -w -r com.aistudio.turnosync.kxtunv.test/com.example.CalendarGestureInstrumentation
```

La prueba calienta y verifica cada recorrido mediante el mes y la altura visibles; un gesto sin efecto hace fallar la ejecución. Emite `gesture_metrics` con `verifiedGestures`, percentiles de duración/layout, `overrunP95`, `deadlineMisses`, `budgetSource`, refresco observado y `droppedReports` (muestras perdidas). En API 31+ compara con el plazo real del fotograma; en API 24–30 declara el fallback por tasa de refresco. Mantener el teléfono desbloqueado, en disposición móvil, y no tocarlo durante la prueba. El panel se abre y se cierra deslizando; tocar la pestaña no lo abre.

El runner nativo vive en `app/src/androidTestPerformance/java`, separado de las pruebas AndroidX de debug. No usa `java.time` ni incluye las dependencias AndroidX de pruebas: las copias desugared y reducidas por separado pueden ocultar clases de la app y provocar errores de enlace al iniciar. Además verifica tres cierres de Rol con Cancelar (`settings_smoke`) y mantiene encendida únicamente su ventana mientras se ejecuta. Una ejecución válida debe terminar con `Verified gestures completed` y `INSTRUMENTATION_CODE: -1`; el código de salida del comando ADB por sí solo no demuestra éxito.

Primero mide `horizontal_new_months`: seis meses consecutivos distintos, sin calentamiento previo de esos destinos, en el proceso nuevo de instrumentación. Restaura el mes inicial fuera de la medición. Después mide `horizontal_repeated` (12 gestos sobre meses visitados, con calentamiento) y `vertical` (12 gestos, con calentamiento). Primera visita no significa caché del sistema vacía. Cada resumen registra meses verificados, distribución cruda de plazos y diagnósticos acotados de timestamps.

En API 31+ no se sustituye un plazo ausente o sospechoso por refresco. Un plazo de 100 ms o más activa una alerta conservadora de plausibilidad, declarada como `budgetValidation=heuristic_only`; no es un umbral de jank ni una garantía de validez para plazos menores. Con plazos sospechosos/ausentes, informes perdidos o inválidos, `deadlineMisses` y `overrunP95` salen como `unavailable`. Los percentiles de duración se conservan como diagnóstico de los informes recibidos; no equivalen a FPS. El fallback por refresco en API 24–30 permanece explícito.

Para contrastar con FrameTimeline en API 31+, después de instalar ambos APKs y desbloquear el teléfono:

```powershell
.\scripts\Measure-CalendarGestures.ps1 -Serial <serial-ADB>
```

El script conserva logs y traza en la carpeta `.build-outputs/bench-036/` que imprime. La captura separa buffers de FrameTimeline y marcadores de la app; detiene únicamente su recorder. Analizar localmente con el [Trace Processor oficial](https://perfetto.dev/docs/analysis/trace-processor) y `scripts/calendar-frametimeline.sql`. Exigir los tres recorridos con muestras de superficie/predicciones y ausencia de pérdidas, descartes o sobrescritura de buffers. Los marcadores excluyen calentamiento y restauración; aún incluyen las pausas internas entre gestos. No subir trazas del dispositivo ni incluirlas en Git.

La compilación del benchmark no sustituye su ejecución en un dispositivo. El 2026-10-07 se verificaron seis primeras visitas a meses distintos, 12 gestos horizontales repetidos, 12 verticales y tres regresos desde Configuración en un Redmi con API 36. El contraste con FrameTimeline confirmó los plazos anómalos de FrameMetrics y mostró retrasos de presentación; el medidor ahora los declara explícitamente. Véanse los resultados y límites en `docs/auditoria-rendimiento-gestos-2026-10-05.md`; el plan 025 conserva pendientes el perfil causal y la comparación equivalente de rendimiento.

## Dónde está cada cosa

| Pieza | Ruta |
|---|---|
| Pantalla principal + split (`CalendarGrid`, `DayDetailPanel`, `DayPanelSection`, `CalendarLegend`, `MonthYearDialog`) | `app/src/main/java/com/example/ui/screens/` |
| Ajustes (diálogos y borradores) | `.../ui/screens/SettingsDialog.kt`, `SettingsDraft.kt` |
| Formularios de ajustes | `.../ui/screens/ShiftPatternSettings.kt`, `LabelSettings.kt` |
| Reglas compartidas de configuración y mensajes UI | `.../data/ShiftConfigRules.kt`, `.../ui/screens/SettingsValidation.kt` |
| Fecha actual compartida, medianoche y cambios del reloj al estar visible | `.../ui/screens/TodayObserver.kt` + `MainViewModel.today` |
| Estado (`MainViewModel` + `Factory`, `referenceType` enum) | `.../ui/viewmodel/MainViewModel.kt` |
| Cálculo de turnos | `.../utils/ShiftCalculator.kt` |
| Feriados oficiales de CR | `.../utils/CRHolidayConfig.kt` |
| Persistencia Room (DB v7, migraciones manuales) | `.../data/database/AppDatabase.kt`, `.../data/entity/`, `.../data/dao/` |
| Notas por fecha y avisos opcionales | `.../data/repository/DayNoteRepository.kt`, `.../ui/screens/DayNoteEditor.kt`, `.../notifications/DayNoteReminders.kt` |

## Deuda conocida

- `plans/` está versionado. La auditoría `docs/auditoria-integral-2026-10-19.md` documenta los hallazgos; el plan `plans/038-saneamiento-por-fases.md` coordina su corrección. Los planes 026–034 se reconciliaron porque sus cierres históricos no correspondían al código integrado.
- Las cuatro fases de 038 se completaron con 121/121 pruebas, builds debug/optimizados correctos y lint sin errores (4 avisos no bloqueantes). Siguen aparte el diagnóstico KSP/APIs obsoletas y las verificaciones físicas indicadas en el plan; no se afirma una mejora de FPS sin medirla.
