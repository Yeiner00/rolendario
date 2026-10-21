# Plan 050: semana visible al ampliar el detalle del día

Fecha: 2026-10-20. Estado: DONE (validación automatizada; sin instalación).
Instrucción posterior: «commit de los cambios, no instalar». Se autoriza el
commit local y se cancela la instalación y validación física de esta entrega.
Autorización: implementar una transición fluida de mes a una sola semana al
llevar el detalle del día al nivel superior.

## Alcance autorizado

- `CalendarGrid.kt`, `CalendarPanelLayout.kt`, `DayPanelSection.kt` y
  `MainScreen.kt`, y helpers de calendario si son necesarios: conservar el mes
  completo en Hidden/Normal y recogerlo hacia la semana del día seleccionado en
  Expanded, con domingo como inicio. Hoy es la selección inicial. Cuando una
  página no contiene la selección, usar el día equivalente de ese mes.
- Medición/colocación del calendario guiadas por el offset del panel; mantener
  las identidades `key(date)`, el coordinador único del pager, el cálculo de
  turnos memorizado y el snap de 150 ms/movimiento reducido.
- Conservar navegación mensual, colores, notas, marcadores y selección. En
  pantallas anchas conservar calendario y detalle lado a lado.
- Pruebas de transición mantenida, reversión, selección, límites de mes,
  alturas reducidas y ausencia de recomposición por píxel; ampliar el runner
  físico si hace falta verificar la semana al expandir.
- Este plan, índice y README. Validación canónica con builds optimizados e
  instalación con `adb install -r` si hay teléfono disponible. Sin commit/push.

## STOP conditions

- Cambios ajenos no delimitables: preservar y detener esa edición.
- Necesidad de DB, dependencias o toolchain: detener esa ampliación y reportar.
- Pérdida de selección, coordinación del pager o regresiones funcionales:
  resolver antes de entregar.
- Fallo de entorno o dispositivo: conservar evidencia y reportar el límite;
  no borrar datos ni modificar seguridad. Los tests/builds no prueban FPS.

## Verificación

- El mes completo se conserva en Hidden/Normal. Entre Normal y Expanded se
  interpolan la altura y posición de las mismas seis filas hacia la semana
  seleccionada. La cabecera queda fija; filas fuera del recorte no se colocan
  ni reciben interacción. No hay una segunda animación ni cálculo de turnos
  por píxel. En ancho >=600 dp se conserva el mes junto al detalle.
- La franja semanal reserva 64 dp + 32 dp por escala de texto, limitada a la
  mitad del espacio en ventanas extremas. Se corrigió una reserva inicial
  insuficiente para la cabecera; la celda semanal normal supera 48 dp en la
  regresión. La última semana permanece dentro del recorte durante el gesto.
- Seis regresiones nuevas correctas: selección y restauración del mes,
  continuidad/reversión sin recomposición y con identidad de nodos estable,
  última fila, dedo mantenido, límites de mes/días adyacentes y ventana corta
  con texto ampliado. Marcadores de nota y feriado visibles en la semana.
- Suite completa del árbol compartido: **167/167**, 0 fallos y 0 omitidas;
  compile/assemble debug y lint correctos (**0 errores, 6 avisos**). Las fuentes
  de `app/src`, scripts y catálogo no cambiaron durante esta validación.
- Había trabajos paralelos de avisos y configuración; se conservan. La caché
  KSP compartida dio corrupción durante compilaciones concurrentes. Se usaron
  salidas y caché de proyecto aisladas, sin borrar archivos ni cambiar Gradle,
  SDK, dependencias o ajustes globales. Hubo intentos previos fallidos por el
  cruce temporal de declaraciones en MainScreen y por consultas de marcadores
  sin acotar; los resultados finales anteriores los sustituyen.
- Evidencia ignorada: `.build-outputs/plan050/final-validation.log`,
  `week-green.xml`, `sources-final-{before,after}.txt` y `final/lint-debug.*`.
- `assemblePerformance` y `assemblePerformanceAndroidTest` correctos, incluida
  optimización R8 de ambos APKs. Evidencia: `performance-build.log` en la misma
  carpeta. La NPE AWT interna de KSP ya registrada apareció de nuevo sin
  impedir el éxito; no se declara resuelta.
- Sin instalación por instrucción expresa. La tentativa inicial de medir el
  APK ya instalado falló (`Process crashed`, código 0); no es una referencia
  válida. No se afirma mejora de FPS ni ausencia de tirones en el teléfono.

## Reproducción de la salida aislada

El init script local `.build-outputs/plan050/isolated.init.gradle` contiene:

```groovy
gradle.beforeProject { project ->
    project.layout.buildDirectory.set(new File(project.rootDir,
        ".build-outputs/plan050/isolated-build/${project.name}"))
}
```

Se ejecutan los mismos checks del script canónico, en dos invocaciones
separadas (el modo del runner performance no expone testDebugUnitTest), con
`--offline --no-configuration-cache --no-parallel --max-workers=1`, heap de
2 GB, `--project-cache-dir .build-outputs/plan050/project-cache` y ese init:

1. `:app:testDebugUnitTest :app:compileDebugKotlin :app:assembleDebug :app:lintDebug`,
   además de `--init-script scripts/validation.init.gradle` y
   `-PvalidationOutputDir=.build-outputs/plan050/final`.
2. `:app:assemblePerformance :app:assemblePerformanceAndroidTest
   -PdeviceTestBuildType=performance`.
