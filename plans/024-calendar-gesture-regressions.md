# Plan 024: estabilidad del calendario y coste de los gestos

Solicitud: corregir lag al cambiar meses/arrastrar detalle y meses que oscilan al volver de ajustes.
Estado: DONE. Correcciones y validación local terminadas; FPS físicos pendientes por ausencia de dispositivo. Plan nuevo sobre el código actual; no reejecuta el plan 017 terminado.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/MainScreen.kt`: sincronización pager/mes y estado del panel.
- `app/src/main/java/com/example/ui/screens/DayPanelSection.kt`: diferir lectura del offset a medición.
- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt`: identidad persistente de celdas.
- `app/src/main/java/com/example/ui/calendar/`: helpers de sincronización/altura si necesarios.
- `app/src/main/java/com/example/MainActivity.kt`: visibilidad interna del NavHost para probar navegación real.
- Pruebas en `app/src/test/java/com/example/ui/`: restauración, navegación durante gestos, mes programático y arrastre sin recomposición por píxel.
- Este plan y su fila en el índice. Sin cambios de dependencias, esquema, datos o publicación.

## Pasos

1. Reproducir discrepancias pager/mes al restaurar y órdenes durante scroll con pruebas acotadas.
2. Eliminar realimentación y órdenes perdidas sin cambiar el gesto horizontal ni precarga.
3. Diferir la lectura continua del panel a layout, conservar tween 150 ms y verificar seguimiento del dedo. Corregir anclas si se confirma mezcla de px/dp.
4. Ejecutar regresiones, suite completa, compileDebugKotlin y assembleDebug.
5. Registrar resultados y límites. Medir FPS/jank en teléfono únicamente si está conectado; no atribuir a Robolectric mediciones de fluidez física.

## STOP conditions

- Cambios concurrentes en las líneas a editar: detener edición y reportar conflicto.
- Necesidad de migración, nueva dependencia, cambio de funciones o borrado de datos: parar ese cambio y reportar.
- Fallo previo del entorno de build que no pueda resolverse con configuración local: reportar validación bloqueada, sin afirmar pruebas verdes.
- Sin teléfono: no cambiar precarga ni afirmar mejora medida de FPS; continuar correcciones funcionales y de invalidación verificables localmente.

## Evidencia

- `adb devices`: sin dispositivos conectados al iniciar.
- Dos LaunchedEffect independientes escriben pager/VM al montar; un return durante scroll descarta el cambio programático sin reintento.
- DayPanelSection lee offset en composición. Expanded calcula normalPx con default 320f pese a que el resto de alturas pasa por densidad.

### Reproducción y cambios

- La validación inicial de Gradle fue satisfactoria (tareas existentes UP-TO-DATE).
- Cinco pruebas nuevas fallaron con el código original: restauración de mes vecino, solicitud durante drag, identidad de celda seleccionada, recomposiciones continuas y ancla expandida a densidad 3.
- Se reemplazaron los dos efectos bidireccionales por un coordinador serial que observa VM y scroll. El VM prevalece al restaurar; durante un gesto se conserva la solicitud pendiente. Se leen valores actuales al atender avisos para evitar emisiones viejas encoladas durante una animación.
- Las cinco pruebas pasaron tras la corrección, junto con una sexta que usa el NavHost real y la flecha de ajustes durante una animación y en tres ciclos adicionales.
- Una prueba adicional detectó que interrumpir la animación con el dedo cancelaba el coordinador. Se captura únicamente esa cancelación local, propagando la cancelación real de la pantalla con ensureActive. Otra prueba verifica que prevalece la última solicitud de mes.
- El panel lee su offset en layout; seis cambios consecutivos de 5 px aumentan su altura 30 px sin incrementar Recomposer.changeCount. Esta prueba verifica invalidaciones, no FPS.
- Las celdas usan la fecha como identidad; la selección actualiza el nodo sin destruirlo. Las anclas reciben todas las dimensiones en píxeles convertidos con la densidad actual.

Referencia técnica: [Compose: diferir lecturas de estado](https://developer.android.com/develop/ui/compose/performance/bestpractices).

### Validación final (2026-09-10)

- `:app:testDebugUnitTest`: BUILD SUCCESSFUL, ejecución completa tras los cambios (56 s). Incluye las ocho pruebas nuevas y las anteriores.
- `:app:compileDebugKotlin`: BUILD SUCCESSFUL (6 s; compilación ya realizada por la suite).
- `:app:assembleDebug`: BUILD SUCCESSFUL (20 s); APK debug generado.
- `git diff --check`: correcto. Sin cambios de dependencias, Room o datos. Commit y push autorizados por solicitud posterior del usuario.
- KSP emitió una excepción auxiliar de AWT durante compilaciones incrementales, sin fallar las tareas. No se cambió el toolchain en esta reparación.
- No se midieron frames/FPS ni se modificó la precarga del pager. Para verificar la percepción de fluidez, repetir los gestos en teléfono físico con el APK de esta compilación.
