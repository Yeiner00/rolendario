# Plan 060: cabecera con HOY y período de 0,55 dp

Fecha: 2026-10-21. Solicitud: probar período de 0,55 dp, acercar ligeramente
mes/año y reducir su letra; sustituir el icono de hoy por HOY centrado en el
espacio hasta el menú, visible únicamente fuera del mes al que pertenece hoy.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt`: grosor de 0,55 dp.
- `app/src/main/java/com/example/ui/screens/MainScreen.kt`: integrar la cabecera
  sin modificar el coordinador del pager, callbacks ni selección del calendario.
- Nuevo `app/src/main/java/com/example/ui/screens/CalendarHeader.kt`: selector
  de mes/año y botón textual HOY, con ajuste de ancho para el mes más largo.
- `HeaderStabilityTest.kt`, `SettingsStateRegressionTest.kt` y, si hace falta,
  `TodayStateRegressionTest.kt` bajo `app/src/test/java/com/example/ui/screens/`:
  adaptar visibilidad y comprobar septiembre, retorno real y límites de controles.
- `README.md`, `plans/README.md` y este plan. Sin DB, dependencias ni recursos.

## Reglas

- Mantener los marcos originales de hoy/selección y el contraste del período
  sobre el gris de meses adyacentes; solo reducir el trazo fino a 0,55 dp.
- Mes/año: base local de 20 sp (antes 22), separación de 4 dp (antes 8), reserva
  estable del mes según el texto más ancho. No recortar septiembre ni superponer.
- HOY: base de 18 sp, color principal de cada tema, sin icono ni fondo permanente.
  Centrado en el espacio restante del selector hasta el menú, con toque >=48 dp.
- Ajustar proporcionalmente las letras al ancho disponible cuando sea necesario,
  sin cambiar la tipografía global, los textos completos ni la posición del año
  al cambiar entre nombres de mes cortos y largos.
- Componer HOY solo si `currentMonth != YearMonth.from(today)`; seleccionar otro
  día dentro del mes actual no lo muestra. Comparar también el año. Mantener el
  espacio vacío al ocultarlo para evitar movimientos de la cabecera.
- Conservar `today_button`, `header_month`, `header_year`, menú, diálogo y
  `goToToday()`. Sin fades nuevos ni lecturas del offset del pager por fotograma.

## Verificación y entrega

- Visibilidad al navegar y al volver; otro día del mes actual; cambio de fecha
  observado. Septiembre y fuente ampliada en 320 dp: texto sin overflow, controles
  separados, HOY centrado y área táctil completa.
- Conservar nombres históricos de pruebas; actualizar las aserciones por el
  cambio de comportamiento expresamente solicitado, sin renombrar tags.
- Focalizadas y validación canónica offline con performance. Commit local aislado,
  sin push; APK optimizado al teléfono conectado, conservando datos, SHA y apertura.

## STOP conditions

- Cambios concurrentes no delimitables: conservarlos y detener esa edición.
- Necesidad de DB, dependencias o cambios del coordinador de gestos: detener esa
  ampliación. Corregir recortes, solapamientos o regresiones antes de entregar.
- Teléfono ausente o instalación rechazada: conservar APK y reportar, sin borrar
  datos ni desinstalar para forzar la actualización. No atribuir FPS a los checks.

## Estado

DONE. Cabecera implementada, período de 0,55 dp y validación completa.

- Mes/año con base de 20 sp, separación de 4 dp y ancho estable según los doce
  nombres completos. HOY con base de 18 sp, centrado antes del menú y toque de
  al menos 48 dp. Al ocultarlo se conserva el espacio; la regla compara mes/año.
- Los estilos finales se vuelven a medir al ajustar a ventanas estrechas o fuente
  ampliada; mediciones cacheadas por ancho, densidad, estilos y año. Sin lecturas
  del desplazamiento continuo ni cambios del coordinador del pager.
- Regresión NATIVE en 320 dp/fuente 1,3: septiembre completo, año y HOY completos,
  controles separados, centro correcto y área táctil. Retorno al día/mes actual,
  ocultación incluso seleccionando otro día del mes y comparación del año.
- El foco inicial detectó una limitación del oráculo: LEGACY medía 1 px por
  carácter. Se activó NATIVE sin dependencias nuevas. La semántica de párrafo
  conserva su ancho asignado y puede marcar `didOverflowWidth` aunque el texto
  completo cabe; se verifican fin de texto, líneas, elipsis y límites reales de
  glifos/altura. Los logs diagnósticos conservan esa evidencia, sin excluir tests.
- Foco final de cabecera: **3/3**. Validación canónica offline con performance:
  **178/178**, sin fallos ni omitidas; Kotlin, debug y ambos APK optimizados
  correctos. Evidencia en `.build-outputs/plan060/final/`.
- Lint: 0 errores, 7 avisos (4 `GradleDependency`, 1 `ModifierParameter`,
  1 `RedundantLabel`, 1 `UnusedResources` del icono anterior de hoy, que queda sin
  consumidor tras sustituirlo por texto). Se conserva el alcance sin editar recursos.
- Revisión estática sin defectos. La entrega al teléfono registra SHA y apertura
  en `.build-outputs/plan060/device/`; sin medición de FPS ni revisión perceptual
  del resultado físico por el agente.
