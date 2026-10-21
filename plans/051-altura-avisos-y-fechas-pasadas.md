# Plan 051: altura de avisos y recordatorios en fechas pasadas

Fecha: 2026-10-20. Estado: DONE (validación automatizada aislada).
Autorización: igualar la altura de tarjetas de feriado/pago con las notas
agregadas y ocultar Avisarme al agregar o editar detalles de días pasados.

## Alcance autorizado

- `DayDetailPanel.kt`: presentar el nombre del feriado o pago en una fila con
  su icono, tipografía bodyMedium y padding de 12 dp, como las notas. Conservar
  colores, esquinas, orden e información; la categoría queda en el icono accesible.
- `DayNoteEditor.kt`, `MainScreen.kt`: mostrar el aviso y su hora solo para hoy
  o fechas futuras; usar la fecha actual reactiva existente y guardar sin aviso
  si el día pasa mientras está abierto el formulario. Conservar la validación
  de hora futura al guardar y los permisos solo para avisos aplicables.
- Pruebas de formulario y comprobaciones existentes de tarjetas, este plan e índice.
- Validación canónica con performance/runner; APK local disponible para revisión.

## STOP conditions

- Cambios ajenos no delimitables: conservarlos y detener esa edición.
- Necesidad de DB, dependencias, temas o gestos: detener esa ampliación y reportar.
- Fallo de pruebas: resolver antes de entregar. Fallo de entorno: conservar
  evidencia y reportar el límite sin atribuirlo al producto.
- Sin push ni instalación; no borrar datos del teléfono.

Petición posterior: «commit de los cambios, no instalar». Autoriza commit local
selectivo de esta corrección y su documentación; sin instalación ni push.

## Verificación

- Antes del arreglo, prueba enfocada: 5 ejecutadas y 1 fallo esperado porque
  el formulario todavía mostraba Avisarme para una fecha pasada. Evidencia:
  `.build-outputs/plan049-red.log` (nombre anterior del plan).
- El árbol compartido recibió cambios paralelos de configuración y calendario,
  delimitables respecto de estos ajustes. Dos intentos de validación quedaron
  interrumpidos: archivo generado de Room ausente en lint y referencia temporal
  a `noteOpenSequence` ausente durante una edición concurrente. Se conservan
  los logs; no se atribuyen a estos ajustes ni se revierten cambios ajenos.
- Se preparó una copia aislada de `589bdfb` con exclusivamente los seis archivos
  de esta corrección. La prueba de integración conserva la firma de MainScreen
  de esa base; el árbol principal conserva la nueva firma del trabajo paralelo.
- Suite canónica aislada: **157/157**, 0 fallos y 0 omitidas. Incluye dos pruebas
  nuevas de hoy/hora pasada y cambio de día con borrador restaurado; se conserva
  el nombre de la regresión de fechas pasadas y se ajusta su resultado esperado.
- Compile/assemble debug y lint correctos: 0 errores y 6 avisos preexistentes.
- `assemblePerformance` y `assemblePerformanceAndroidTest` correctos, incluida
  optimización R8 de ambos APKs. El script completo terminó con código 0.
- Los archivos principales de tarjetas/formulario coinciden con los validados
  tras normalizar finales de línea. El árbol compartido conserva el paso de
  `today` al editor y los cambios paralelos; esta validación no certifica esos
  otros cambios ni constituye comprobación visual o física.
- Evidencia copiada a `.build-outputs/plan051/isolated/` y
  `.build-outputs/plan051/isolated-validation.log`. Sin instalación ni push;
  commit local solicitado posteriormente, con staging selectivo.
