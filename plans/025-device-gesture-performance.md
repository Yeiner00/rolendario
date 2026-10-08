# Plan 025: medir y corregir lag real de ambos gestos

Estado: IN PROGRESS. Parte de c696aa8. El usuario sigue viendo lag en teléfono y exige panel solo por deslizamiento.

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
