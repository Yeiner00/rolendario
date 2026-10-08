# Plan 035: aplicar F01, F02 y F03 de la auditoría de gestos

Estado: DONE (correcciones y validación local). Autorizado por el usuario el 2026-10-05: aplicar, validar, commit y push. La medición física permanece en el plan 025.

## Alcance autorizado

- `app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt`.
- `app/src/main/java/com/example/ui/screens/{MainScreen,DayPanelSection,CalendarPanelLayout,CalendarGrid}.kt`.
- Regresiones en `app/src/test/java/com/example/ui/{calendar,screens}/` y pruebas del medidor en `app/src/test/java/com/example/`.
- Runner nativo `app/src/androidTestPerformance/java/com/example/CalendarGestureInstrumentation.java` (antes en `androidTest`) y helper Java puro en `app/src/sharedTest/java/com/example/`. Aislar el runner performance de las dependencias AndroidX de pruebas para evitar conflictos de enlace con la app optimizada; conservar las pruebas debug.
- Infraestructura performance pendiente del plan 025: `app/build.gradle.kts`, `app/proguard-test-rules.pro`, `app/src/performance/AndroidManifest.xml`, `app/src/main/res/xml/{backup_rules,data_extraction_rules}.xml`. Sin cambiar versiones ni agregar dependencias.
- `README.md`, informe de auditoría, este plan e índice.
- Conservar la apertura por deslizamiento y accesibilidad; animaciones 150/400 ms, tags y nombres de tests existentes estables. No cambiar base de datos ni Settings.

## Pasos

1. Guardar el estado inicial de los archivos afectados en `.build-outputs/`; revisar Git y remoto.
2. Agregar regresiones que fallen por altura limitada y cierre desde contenido expandido.
3. F01: reservar calendario y leyenda con medición real; calcular anclas dentro del presupuesto efectivo. En ventanas sin altura para tres estados, eliminar anclas duplicadas y elegir un estado existente.
4. F02: compartir deltas y velocidad del scroll interno con el panel. El contenido baja hasta su inicio antes de contraer el panel; el arrastre inverso expande primero el panel.
5. F03: usar geometría y mes visibles para verificar cada gesto; plazo real por fotograma en API 31+, fallback declarado por refresco en API 24–30, registrar pérdida de muestras y drenar callbacks antes de resumir. Probar cálculos con muestras sintéticas.
6. Ejecutar regresiones, suite completa, compileDebugKotlin, assembleDebug, assemblePerformance y assemblePerformanceAndroidTest.
7. Documentar resultados, revisar diff e índice, commit acotado y push explícitamente pedido. Verificar SHA remoto.

## STOP

- Cambios concurrentes incompatibles: detener solo la parte afectada y reportar; no sobrescribir.
- Necesidad de esquema, dependencias nuevas o cambios en ajustes/seguridad: detener esa ampliación.
- Regresión funcional o pérdida de seguimiento del gesto: corregir antes de commit.
- Sin dispositivo: completar correcciones, pruebas y builds; mantener pendiente la validación física del plan 025 y O01. No afirmar FPS ni modificar precarga.
- Divergencia remota: no forzar push ni reescribir historia; preservar el trabajo y evaluar integración segura.
- Ningún secreto, keystore, artefacto generado o contenido de `docs/superpowers/` entra al commit.

## Validación

- Regresiones iniciales reprodujeron el desacople de altura y el cierre bloqueado antes de la corrección.
- 82 pruebas ejecutadas: 82 correctas, 0 fallos, 0 omitidas. Incluyen 6 nuevas regresiones de ventana/scroll, 5 del cálculo de métricas y 1 de presupuestos de anclas.
- `:app:compileDebugKotlin` y `:app:assembleDebug`: BUILD SUCCESSFUL.
- `:app:assemblePerformance` y `:app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance`: BUILD SUCCESSFUL, con R8 para ambos APKs.
- Conservados tags existentes y test de ausencia de clic; probado seguimiento continuo sin recomposición.
- Se integra la infraestructura performance pendiente del plan 025, necesaria para reproducir el benchmark desde el repositorio.
- ADB no detectó dispositivos. F03 está probado con muestras sintéticas y compilado; su ejecución en hardware y O01 siguen pendientes. No se cambió precarga ni configuración del teléfono.
- KSP sigue emitiendo una excepción interna AWT en algunas ejecuciones; los checks terminaron con exit 0. Queda fuera del alcance de gestos.
- El commit y push se ejecutan tras la revisión final del índice. Se excluye el archivo histórico pendiente en `docs/superpowers/`.

### Continuación del 2026-10-07

- Las correcciones F01–F03 quedaron en `48ca006`. La ejecución posterior en el Redmi expuso conflictos entre clases desugared de la app y del APK de pruebas; se corrige F03 con el source set nativo aislado y fechas de plataforma, sin nuevas dependencias ni cambios de renderizado.
- Validación repetida: 82/82 pruebas ejecutadas; compileDebugKotlin, assembleDebug, assembleDebugAndroidTest, assemblePerformance y assemblePerformanceAndroidTest correctos. El APK de pruebas performance contiene únicamente clases propias del runner/helper y sus lambdas, sin copias AndroidX ni `j$.time` definidas.
- El teléfono está conectado pero dormido, y la actualización anterior del medidor fue rechazada por Android. La ejecución física sigue pendiente en el plan 025; no se consideran válidas las métricas de esos intentos.
- Después de desbloquear el Redmi, la instalación del medidor y la ejecución física terminaron correctamente: 12 gestos horizontales, 12 verticales, tres regresos desde Configuración y gesto posterior verificados. La app instalada coincide con el SHA256 validado. Los plazos de fotograma resultaron anómalos: se documentan en el plan 025, que conserva pendiente la comparación fiable de rendimiento; no se afirma ausencia de tirones ni mejora de FPS.
