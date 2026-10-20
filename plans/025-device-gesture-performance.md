# Plan 025: medir y corregir lag real de ambos gestos

Estado: IN PROGRESS (gestos y smoke físico verificados; medidor contrastado en 036 y línea base del árbol saneado en 039; perfil causal y comparación de rendimiento pendientes). Parte de c696aa8. El usuario sigue viendo lag en teléfono y exige panel solo por deslizamiento.

## Alcance

- `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/proguard-test-rules.pro`, `app/src/performance/AndroidManifest.xml`: variante performance no depurable, optimizada con R8 y firmada localmente con la clave debug para actualizar sin borrar datos. Sin nuevas dependencias.
- `app/src/main/res/xml/{backup_rules,data_extraction_rules}.xml`: retirar únicamente exclusiones inválidas que bloquean lint de release; conservar exactamente la lista de preferencias y DB incluidas. No cambiar datos ni ampliar el backup.
- `app/src/main/java/com/example/ui/screens/{MainScreen,CalendarGrid,DayPanelSection,DayDetailPanel}.kt` y helpers de calendario: reducir trabajo de render/medición demostrado; quitar clic de apertura del panel. Conservar navegación, días/turnos/feriados, accesibilidad, animación 150/400 ms y sincronización del plan 024.
- Pruebas UI locales/instrumentadas, helpers de medición en `scripts/`, este plan e índice. Artefactos temporales solo en `.build-outputs/` (ignorado); lectura puntual de APK/reportes propios generados para validación, no exploración de cachés.
- README: instalación optimizada y reproducción de mediciones; release también habilita R8 para no distribuir builds sin optimizar.
- Instalar por ADB en el mismo teléfono ya autorizado, con `install -r`, conservando datos. No publicar ni hacer push automáticamente.

## Pasos

1. Medir el APK instalado con gestos repetibles, capturar gfxinfo/framestats de la app y geometría UI sin capturas de imagen.
2. Comparar código actual en variante optimizada antes de modificar su renderizado. El APK instalado anteriormente era debug; no representa rendimiento de distribución.
3. Eliminar clic del panel. Si persiste coste en layout, estabilizar tamaños internos para que el arrastre no remida texto/celdas cada píxel. Si el coste horizontal se concentra al estrenar página, medir precarga acotada o simplificación de nodos.
4. Repetir medición equivalente después de cada cambio; conservar cambios que reduzcan coste sin romper gestos/visibilidad. Registrar límites y dispositivo.
5. Suite local, compileDebugKotlin, assembleDebug, assemblePerformance, smoke de configuración y APK optimizado instalado.

## STOP

- Sin dispositivo operativo: continuar build, eliminación del botón y pruebas; no afirmar mejora medida en teléfono ni cambiar precarga especulativamente.
- Conflicto de firma: no desinstalar ni borrar datos, reportar bloqueo.
- Necesidad de esquema/datos/dependencias nuevas o conflicto con cambios concurrentes: parar ese cambio y reportar.
- No cambiar globalmente refresco, animaciones, ahorro de batería o configuración del teléfono para simular mejora.
- Si un cambio de renderizado regresa comportamiento o métricas, corregirlo o revertir únicamente ese cambio.

## Resultados

- 2026-10-07: retomado sobre `48ca006633fddb1e0aa60403fb73b039040319cc` (incluye las correcciones locales del plan 035). Teléfono Redmi `25062RN2DL`, Android 16 / API 36, conectado por ADB.
- APK performance instalado con `install -r`, sin borrar datos. SHA256 `53D3FEDB046E3CC360D660C56370DA28CD31F843B98BFC9B8A87FB585F020D30`. Arranque normal confirmado con `am start -W` (`Status: ok`).
- Suite: 82 pruebas, 0 fallos, 0 errores, 0 omitidas; compileDebugKotlin, assembleDebug, assemblePerformance y assemblePerformanceAndroidTest correctos antes de medir.
- El medidor original cerró el proceso con `NoSuchMethodError: j$.time.YearMonth.now()`; retirar solo java.time reveló otro conflicto `IncompatibleClassChangeError` entre copias de clases desugared. Corregido aislando runner/estadísticas de las dependencias AndroidX de pruebas, con source set Java propio y APIs de fechas de plataforma. Se conserva la configuración de pruebas debug y la optimización de la app.
- Agregado smoke físico de tres regresos por la flecha de Configuración, estabilidad de mes durante 1,5 s y gesto posterior; pendiente de ejecución exitosa junto con ambos recorridos. La ventana del medidor evita apagarse durante la ejecución sin cambiar ajustes globales.
- Logs de intentos en `.build-outputs/perf-2026-10-07/`. El primer runner aislado ya no cerró el proceso, pero rechazó la medición al no ver el calendario: teléfono dormido (`mWakefulness=Asleep`). Solicitado desbloqueo. La siguiente actualización del medidor fue rechazada por el teléfono (`INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`); solicitada aceptación local.
- Medición física aún pendiente: los intentos fallidos no son muestras válidas. No se modificó renderizado ni precarga basándose en ellos.
- Continuación validada el 2026-10-07: suite ejecutada de nuevo (82/82); compileDebugKotlin, assembleDebug, assembleDebugAndroidTest, assemblePerformance y assemblePerformanceAndroidTest correctos. Inspección puntual del DEX del APK propio: solo clases del runner/helper y sus lambdas, sin clases AndroidX ni `j$.time` definidas. El teléfono continúa dormido; desbloqueo y aceptación local de la instalación siguen pendientes. El usuario autorizó commit y push de las correcciones mediante el plan 035.
- Tras el desbloqueo por el usuario: actualización del APK de pruebas con `install -r` correcta. El SHA256 del APK performance instalado coincide con el artefacto validado (`53D3FEDB046E3CC360D660C56370DA28CD31F843B98BFC9B8A87FB585F020D30`); runner `7E181DA63F97C6180DF461F53F3D27552CAAAEB8DE4A4B8D3A0EB3D49974EEAD`.
- Ejecución física completada: `Verified gestures completed` e `INSTRUMENTATION_CODE: -1`. Horizontal: 12 gestos verificados, 2594 informes, p95 total 22,753 ms, layout p95 0,118 ms. Vertical: 12 gestos, 1264 informes, p95 total 27,676 ms, layout p95 0,104 ms. Refresco observado 120 Hz; 0 informes perdidos o inválidos según el helper. Smoke: tres regresos por la flecha, mes estable y deslizamiento posterior correctos.
- Límite nuevo: `overrunP95=-8008.624` ms horizontal y `-31.928` ms vertical, con `deadlineMisses=0/10`. El plazo horizontal de varios segundos es anómalo; el helper solo verifica positividad del presupuesto, por lo que `invalidReports=0` no certifica su plausibilidad. No usar esos contadores como evidencia de ausencia de jank ni los percentiles como FPS. Pendiente contrastar plazos con trazas de FrameTimeline antes de comparar rendimiento. No se cambia renderizado ni precarga con esta evidencia.
- Evidencia propia: `.build-outputs/perf-2026-10-07/verified-run-8ffd397.txt`. `gfxinfo` posterior no conservó estadísticas: el proceso había terminado con la instrumentación. Se dejó la app abierta (`am start -W`, `Status: ok`). Sin borrar datos ni modificar ajustes globales.
- Plan 036 completado: medidor con distribución cruda y rechazo explícito de plazos dudosos; seis primeras visitas a meses distintos, separadas de calentamiento/retorno. Suite final 87/87 y captura FrameTimeline completa en `.build-outputs/bench-036/20261008-054227/`. Sus presupuestos fueron 11,667 ms, frente a máximos de FrameMetrics de 3787/15449/546 ms. Ahora no se publica un falso contador de cumplimiento para esos casos.
- FrameTimeline registró 20/640, 29/1297 y 31/633 muestras clasificadas con `App Deadline Missed` (meses nuevos, repetidos, panel); predominan también estados Buffer Stuffing. Quedan pendientes atribución de coste/latencia y comparación equivalente antes/después. Los recorridos incluyen pausas internas y son cargas diferentes; no prueban mejora de FPS ni el coste exclusivo de primera composición. No se modificó código de producción ni precarga en 036.
- 2026-10-19, continuación 039 tras saneamiento 038: app/runner performance actualizados con `install -r`, conservando datos. Tres ejecuciones válidas: 90 gestos medidos y nueve regresos desde Configuración verificados; nueve ventanas FrameTimeline completas con predicciones de 11,667 ms y sin pérdidas/errores ni descarte/sobrescritura por buffer. Persisten `App Deadline Missed`, Buffer Stuffing y deadlines sospechosos de FrameMetrics. Fuentes de la fase 4 local identificadas mediante hashes de APK/fuentes; no se comparan estas muestras contra las históricas como antes/después. Informe y siguiente alcance causal en `docs/validacion-fisica-base-2026-10-19.md`; no se modificó producción ni precarga. Perfil causal y comparación permanecen pendientes; 039 cierra solo regresión y línea base física actual.
