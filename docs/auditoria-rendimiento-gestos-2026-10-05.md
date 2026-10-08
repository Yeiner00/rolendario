# Auditoría de rendimiento y gestos del calendario

Fecha: 2026-10-05, Costa Rica. Rama `main`, HEAD `049c056`, incluyendo los cambios locales que ya existían al iniciar la revisión.

Se reprodujeron dos problemas de interacción del panel. También se identificaron limitaciones del benchmark y trabajo de medición durante el arrastre. Las pruebas de sincronización entre pager y ViewModel pasan. No hay dispositivo conectado: esta auditoría no determina FPS ni atribuye tirones físicos a una causa definitiva.

No se modificaron fuentes de la aplicación, pruebas existentes, configuración Gradle del proyecto, catálogo de dependencias ni planes. Las comprobaciones adicionales están en `.build-outputs/audit-2026-10-05/`, ignorado por Git, y se incorporan únicamente cuando se usa el init script con `-PauditProbes`.

## Hallazgos

### F01 — P2: las anclas superan la altura disponible

En una ventana de poca altura, el panel deja de seguir al dedo antes de alcanzar las posiciones Normal o Expanded. Normal se fija en 320 dp y Expanded nunca baja de 384 dp; la medición limita posteriormente la altura al máximo del contenedor. Por tanto, las posiciones del gesto y la altura visible dejan de coincidir. Esto afecta ventanas pequeñas y multiventana en la rama móvil, cuyo corte depende del ancho, no de la altura.

Evidencia: [DayPanelSection.kt, anclas](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayPanelSection.kt:83), [limitación durante la medición](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayPanelSection.kt:124), [DayPanelAnchors.kt](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt:14).

La comprobación con el componente real, densidad 1 y un contenedor de 300 dp produjo:

```text
AUDIT_SHORT_WINDOW available=300 normal=320 expanded=384 offset=320->352 visible=300.0->300.0
```

La altura permaneció inmóvil mientras el offset avanzó 32 px. El test existente de pantalla corta solo exige Expanded > Normal, de modo que no detecta el desacople.

Corrección propuesta: derivar las posiciones del espacio que realmente puede ocupar el panel, reservando espacio para calendario y leyenda. Si no caben tres alturas distintas, definir explícitamente qué estados conserva esa ventana. Probar el gesto y la geometría, además del orden de las anclas.

### F02 — P2: el contenido expandido captura el gesto de cierre

Cuando el panel está expandido, su contenido habilita `verticalScroll`. El padre usa `anchoredDraggable`, pero no conecta los deltas del scroll interno con el arrastre. Deslizar hacia abajo dentro del contenido, incluso cuando ya está arriba del todo, mantiene el panel expandido. El mismo desplazamiento iniciado en la cabecera sí lo cierra.

Evidencia: [MainScreen.kt](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/MainScreen.kt:154), [DayPanelSection.kt](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayPanelSection.kt:129), [DayDetailPanel.kt](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayDetailPanel.kt:164).

La comprobación con el componente real, altura 600 dp y fuente al doble del tamaño confirmó el scroll interno en posición 0 y obtuvo:

```text
AUDIT_EXPANDED_BODY scrollMax=151.0 bodySwipeOffset=420.0->420.0 headerSwipeFinal=Hidden
```

Corrección propuesta: coordinar el scroll y el panel para que el desplazamiento descendente sobrante al llegar al inicio contraiga el panel, conservando el scroll del contenido y la apertura mediante deslizamiento. El mecanismo aplicable está documentado en [nested scrolling de Compose](https://developer.android.com/develop/ui/compose/touch-input/scroll/nested-scroll-modifiers).

### F03 — P2: el benchmark no permite certificar la fluidez de los gestos

El runner mide `TOTAL_DURATION`, cuenta valores mayores de 16,67 ms y solo exige más de 100 fotogramas recogidos. No comprueba el mes visible ni el estado o la altura alcanzada por el panel después de cada gesto. Tampoco registra los informes perdidos indicados por el listener.

Evidencia: [CalendarGestureInstrumentation.java, listener](C:/Users/usuario/Documents/Codex/Rolendario/app/src/androidTest/java/com/example/CalendarGestureInstrumentation.java:42), [criterio y métricas](C:/Users/usuario/Documents/Codex/Rolendario/app/src/androidTest/java/com/example/CalendarGestureInstrumentation.java:62), [coordenadas de los recorridos](C:/Users/usuario/Documents/Codex/Rolendario/app/src/androidTest/java/com/example/CalendarGestureInstrumentation.java:81).

`over16` es una métrica descriptiva, pero no equivale al número de fotogramas que incumplen su plazo. A 120 Hz, un intervalo nominal es de 8,33 ms: un fotograma de 12 ms queda fuera de ese contador. Android documenta [FrameMetrics.DEADLINE](https://developer.android.com/reference/android/view/FrameMetrics#DEADLINE), disponible desde API 31, para comparar la duración con el plazo asignado al fotograma. Los informes perdidos del listener son pérdida de muestras, no una medida directa de fotogramas de pantalla perdidos; véase [OnFrameMetricsAvailableListener](https://developer.android.com/reference/android/view/Window.OnFrameMetricsAvailableListener).

Corrección propuesta: validar primero que cada recorrido produce el gesto esperado; registrar el plazo real por fotograma cuando esté disponible, la tasa de refresco y las muestras perdidas. Separar recorridos con contenido vacío, feriados y texto ampliado. Confirmar ejecución en dispositivo antes de cerrar el plan 025.

### O01 — coste demostrado; impacto en FPS pendiente de medir

Leer el offset durante el layout evita recomposición, pero el código sigue cambiando las restricciones de altura del contenido. En la rama móvil, el calendario ocupa la altura restante con `weight(1f)`, por lo que el cambio del panel también cambia el espacio del calendario.

Evidencia: [DayPanelSection.kt](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayPanelSection.kt:113), [MainScreen.kt](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/MainScreen.kt:292).

Una comprobación aislada con `CalendarDaysGrid` real, el panel real y la misma distribución vertical de calendario/leyenda/panel observó:

```text
AUDIT_LAYOUT offsetSteps=6 gridMeasures=6 recompositions=0
```

El contador mide las entradas a medición del grid; no cronometra cada texto ni es una medición de la pantalla completa en hardware. Confirma trabajo que la prueba existente de recomposición no controla. La distinción entre medición y colocación está explicada en las [fases de Compose](https://developer.android.com/develop/ui/compose/phases).

Siguiente paso: perfilar `LAYOUT_MEASURE_DURATION` en la build optimizada y en el mismo dispositivo antes de cambiar el diseño. Evaluar medidas estables o colocación/recorte solo si el perfil demuestra una mejora y se preserva el comportamiento del calendario. No se propone aumentar la precarga de meses sin evidencia física.

## Qué funciona y qué se verificó

- El coordinador único del pager conserva solicitudes hechas durante un gesto, soporta interrupciones de animación y mantiene el mes al volver de Ajustes; las regresiones actuales pasan.
- El tap en la pestaña oculta no abre el panel, y existe una acción de accesibilidad para mostrarlo.
- La identidad de las celdas se conserva al seleccionar otro día; los cálculos del grid se memorizan por mes y configuración.
- Ambas ramas usan `beyondViewportPageCount = 0`; se mantienen las animaciones de 150 ms del panel y 400 ms del cambio de mes.
- Suite existente ejecutada de nuevo, sin reutilizar su resultado: **70 pruebas, 70 correctas, 0 fallos, 0 omitidas**.
- Tres comprobaciones temporales: **3 correctas**, que confirman los comportamientos descritos; no son pruebas de aceptación de las correcciones propuestas.
- `:app:compileDebugKotlin` y `:app:assembleDebug`: **BUILD SUCCESSFUL**.
- `:app:assemblePerformance` y `:app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance`: **BUILD SUCCESSFUL**, incluida la optimización R8 de ambos APKs. Esto verifica su construcción; la ejecución del runner en dispositivo sigue pendiente.
- `git diff --check`: correcto. Los cambios locales previos se conservaron.

Incidencia de herramienta: durante KSP de performance se imprimió una `NullPointerException` interna en `AWT-EventQueue-0`. Las tareas continuaron y el comando terminó con exit 0 y `BUILD SUCCESSFUL`. No se investigó ese incidente de toolchain dentro del alcance de gestos.

## Reproducción local

Desde la raíz del repositorio, con JDK y SDK del entorno canónico:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

# Ejecuta la suite existente y muestra el conteo real.
.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin :app:assembleDebug --init-script .build-outputs\audit-2026-10-05\verify.init.gradle --no-configuration-cache --console=plain

# Agrega únicamente las comprobaciones temporales de esta auditoría.
.\gradlew.bat :app:testDebugUnitTest --tests com.example.ui.screens.CalendarPerformanceAuditProbe -PauditProbes --init-script .build-outputs\audit-2026-10-05\verify.init.gradle --no-configuration-cache --console=plain

# Compila la variante optimizada y su APK de instrumentación.
.\gradlew.bat :app:assemblePerformance :app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance --console=plain
```

El primer intento de las comprobaciones temporales no encontró tests porque el init script registraba fuentes Kotlin como Java; se corrigió el script temporal usando `AndroidSourceSet.kotlin`, conforme a AGP 9. Esto no fue un fallo de la aplicación. Los resultados 70/70 y 3/3 corresponden a ejecuciones efectivas separadas.

## Límite de la auditoría

`adb devices -l` devolvió una lista vacía. El [plan 025](C:/Users/usuario/Documents/Codex/Rolendario/plans/025-device-gesture-performance.md) indica: «Sin dispositivo operativo: continuar build, eliminación del botón y pruebas; no afirmar mejora medida en teléfono ni cambiar precarga especulativamente». Se respeta ese límite: no se instaló ningún APK, no se ejecutó instrumentación en hardware y no se afirmaron mejoras físicas.

Al cerrar la fase de auditoría, quedaron propuestas las correcciones F01/F02/F03 y el perfil físico O01. En esa fase no se realizaron commit ni push.

## Aplicación autorizada de F01–F03

El usuario autorizó aplicar las correcciones, validar, crear commit y hacer push. Se ejecutó el [plan 035](C:/Users/usuario/Documents/Codex/Rolendario/plans/035-correcciones-auditoria-gestos.md).

- **F01 aplicado:** se mide la leyenda y se reserva altura para el calendario; las anclas del panel usan el presupuesto real. Normal se adapta en ventanas pequeñas y se omiten estados duplicados cuando no caben. Se probaron el seguimiento del dedo, una ventana menor que la pestaña, el cambio de tamaño y el espacio reservado al calendario.
- **F02 aplicado:** el scroll interno devuelve al panel los deltas descendentes que quedan al llegar al inicio; al invertir el gesto, el panel se expande antes de desplazar contenido. Se probaron cierre desde contenido y retorno parcial del texto sin contraer prematuramente.
- **F03 implementado:** cada recorrido exige un cambio de mes o altura visible; usa geometría accesible, registra el plazo real en API 31+ y declara el fallback por refresco en versiones anteriores. Registra muestras perdidas e inválidas y drena callbacks antes del resumen. El helper Java se comparte solo entre tests, fuera del APK de la aplicación.
- **O01 pendiente:** no se rediseñó el renderizado ni se modificó la precarga sin perfil físico.

Validación posterior: **82/82 pruebas**, compilación Kotlin debug, APK debug, APK performance y APK de instrumentación performance correctos, incluida la optimización R8. Los tags y nombres de pruebas existentes se conservaron. La pestaña sigue sin acción de clic y mantiene accesibilidad.

La infraestructura performance que ya estaba pendiente se integra como soporte del benchmark. El archivo histórico ajeno a esta tarea permanece sin incluir. El commit y push solicitados se realizan después de revisar el índice.

ADB volvió a devolver una lista vacía. La ejecución del runner en hardware y las mediciones físicas siguen pendientes en el plan 025; no se presentan FPS como verificados.

## Continuación del 2026-10-07

Las correcciones se guardaron en `48ca006`. El Redmi conectado posteriormente permitió detectar errores de enlace del medidor (`NoSuchMethodError` e `IncompatibleClassChangeError`) causados por copias desugared de las dependencias de pruebas. F03 se completa aislando el runner nativo en `androidTestPerformance`, sin dependencias AndroidX de pruebas ni APIs `java.time`; las pruebas AndroidX de debug se conservan. El runner añade tres regresos desde Configuración y exige éxito explícito de instrumentación.

Validación repetida: **82/82 pruebas**, compileDebugKotlin, assembleDebug, assembleDebugAndroidTest, assemblePerformance y assemblePerformanceAndroidTest correctos. La inspección puntual del APK del medidor confirmó que no define clases AndroidX ni `j$.time`.

La medición física permanece pendiente: el teléfono está dormido y Android rechazó la actualización anterior del APK de pruebas. Los intentos fallidos no prueban rendimiento ni validan el smoke físico. Se mantienen pendientes O01 y el plan 025, sin cambios especulativos de renderizado o precarga.

### Ejecución física posterior al desbloqueo

La actualización del medidor terminó con `Success` y el benchmark con `Verified gestures completed` e `INSTRUMENTATION_CODE: -1`. Dispositivo: Redmi `25062RN2DL`, Android 16/API 36, refresco observado 120 Hz. Se comprobó que el APK optimizado instalado coincide con el artefacto validado: SHA256 `53D3FEDB046E3CC360D660C56370DA28CD31F843B98BFC9B8A87FB585F020D30`.

| Recorrido | Gestos verificados | Informes | Total p95 (ms) | Layout p95 (ms) | Informes perdidos |
|---|---:|---:|---:|---:|---:|
| Horizontal | 12 | 2594 | 22,753 | 0,118 | 0 |
| Vertical | 12 | 1264 | 27,676 | 0,104 | 0 |

Tres regresos por la flecha de Configuración conservaron el mes durante 1,5 s cada uno; el gesto posterior también funcionó. Estos resultados validan el comportamiento del recorrido automatizado en este dispositivo. Se conservan los datos y los ajustes globales; la app quedó abierta al finalizar.

**Límite de rendimiento:** el runner informó `overrunP95=-8008.624` ms horizontal y `-31.928` ms vertical, con `deadlineMisses=0/10`. El plazo horizontal de varios segundos es anómalo. El helper cuenta como válido cualquier presupuesto positivo: `invalidReports=0` no valida su plausibilidad. Según la [API FrameMetrics](https://developer.android.com/reference/android/view/FrameMetrics#DEADLINE), DEADLINE representa el tiempo asignado al fotograma; esta ejecución requiere contraste con FrameTimeline antes de usar los contadores de plazos para evaluar jank. Los percentiles de duración registrados no equivalen a FPS ni demuestran mejora frente a una línea base.

Evidencia completa propia: `.build-outputs/perf-2026-10-07/verified-run-8ffd397.txt` (ignorado). La lectura de `gfxinfo` posterior no encontró el proceso, ya terminado por instrumentación; no aporta una comparación adicional. O01 y la validación de rendimiento del plan 025 siguen pendientes. No se modifica renderizado ni precarga con estos datos.

## Plan 036: medidor y primera visita a meses (2026-10-07)

Se aplicaron los puntos 1 y 2 solicitados. El medidor conserva distribución cruda de plazos y muestras acotadas de timestamps. En API 31+ no reemplaza un plazo ausente o sospechoso por refresco. Plazos de 100 ms o más activan una alerta de plausibilidad, declarada como `heuristic_only`; no es un umbral de jank ni garantiza validez de valores menores. Con presupuesto dudoso o informes incompletos, `deadlineMisses` y `overrunP95` salen `unavailable`; las duraciones recibidas se conservan como diagnóstico.

El recorrido inicial verifica seis meses consecutivos distintos, noviembre 2026–abril 2027, sin calentarlos previamente en ese proceso. Restaura el mes inicial fuera de la medición. Después verifica 12 gestos horizontales repetidos con calentamiento y 12 verticales. Los tres regresos desde Configuración conservaron el mes y el gesto posterior funcionó. La instrumentación finalizó con éxito explícito.

Validación: **87/87 pruebas**, builds debug/AndroidX y performance/R8 correctas. App instalada mediante `-r`, SHA256 `8BB4AA2672138ADA6F0F05B2E34CDF40B071CA105B167A1BA6DADEF5A9AE03EE`; medidor final `EA0A70829301F7F7213EADC1F420694F4684CD011C1174FC22F84C5174056953`. Se conservaron datos y ajustes globales; la app quedó abierta.

### Contraste con FrameTimeline

Se capturó y analizó localmente FrameTimeline con marcadores propios de cada recorrido. La traza final conserva las tres ventanas y las predicciones de todas sus muestras de superficie:

| Recorrido | Gestos | Informes FrameMetrics | Total p95 informado (ms) | Superficies FrameTimeline | App Deadline Missed | Jank de cualquier tipo |
|---|---:|---:|---:|---:|---:|---:|
| Primera visita a meses distintos | 6 | 1280 | 16,289 | 640 | 20 | 185 |
| Meses repetidos | 12 | 2594 | 22,806 | 1297 | 29 | 716 |
| Panel | 12 | 1266 | 31,950 | 633 | 31 | 617 |

Las predicciones de FrameTimeline asignaron **11,667 ms** en las tres ventanas. FrameMetrics devolvió rangos de **11,667–3787,187 ms**, **7680,081–15448,887 ms** y **11,667–546,428 ms**, respectivamente. El guard detectó 1255/2594/1086 plazos sospechosos, y los tres resúmenes publicaron cumplimiento `unavailable`. FrameMetrics produjo dos informes por muestra de superficie en estos recorridos; sus contadores y percentiles no equivalen a fotogramas presentados ni a FPS.

Las clasificaciones de jank incluyen principalmente Buffer Stuffing además de los incumplimientos de la app. Según [FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline), ese estado señala colas de buffers y latencia de presentación, y puede coexistir con trabajo terminado a tiempo. La captura detecta retrasos en este recorrido automatizado; no identifica por sí sola la causa en Compose, GPU o el driver del benchmark. Tampoco compara cargas idénticas antes y después: primera visita y recorrido repetido usan meses/cargas diferentes y mantienen pausas internas.

Salud de la captura final: sin estadísticas `data_loss`/`error` positivas, sin descartes ni sobrescritura de los buffers 0/1, sin muestras de superficie inconclusas ni predicciones duplicadas. `traced_chunks_discarded=7` es un contador informativo global del servicio, conservado por separado; la [implementación de GetTraceStats](https://github.com/google/perfetto/blob/main/src/tracing/service/tracing_service_impl.cc) lo toma del estado del servicio, a diferencia de los contadores de la sesión/buffer. No se atribuye automáticamente a pérdidas de esta captura.

Evidencia propia ignorada: `.build-outputs/bench-036/20261008-054227/{instrumentation.txt,calendar.perfetto-trace,frametimeline.csv}`; el directorio usa UTC y la ejecución corresponde al 2026-10-07 en Costa Rica. Las capturas anteriores con buffers insuficientes se excluyen como contraste completo. Configuración reproducible y consultas: `scripts/{Measure-CalendarGestures.ps1,calendar-frametimeline.pbtxt,calendar-frametimeline.sql}`. No se subieron trazas a servicios externos.

Los puntos 1 y 2 están completados. La separación de arrastre/animación/reposo, el perfil causal y una comparación equivalente de rendimiento permanecen pendientes en el plan 025; no se cambió código de producción, layout ni precarga en 036.
