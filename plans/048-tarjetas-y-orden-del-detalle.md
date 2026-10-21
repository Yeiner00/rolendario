# Plan 048: esquinas y orden del detalle del día

Publicación autorizada posteriormente: «commit y push de los cambios» (2026-10-20).

Fecha: 2026-10-20. Estado: DONE (validación automatizada e instalación).
Autorización: igualar las esquinas de las tarjetas de notas/recordatorios con
Agregar, salario y feriados; mostrar primero los avisos fijos y debajo las notas.

## Alcance autorizado

- `DayNoteEditor.kt`, función `DayNotesList`: radio explícito de 8 dp en la
  tarjeta de cada nota, igual al botón Agregar y a salario/feriados.
- `DayDetailPanel.kt`: mantener Agregar y colocar feriado/salario antes de la
  lista de notas, incluido su estado de carga/error. Conservar el orden entre
  notas, edición, recordatorios, tags y desplazamiento existentes.
- Ajustar una comprobación funcional existente si hace falta cubrir el orden
  visual; README, índice y este plan.
- Validación canónica con APKs optimizados/runner e instalación con
  `adb install -r` si el teléfono está disponible.

## STOP conditions

- Cambios ajenos no delimitables: preservarlos y detener esa edición.
- Necesidad de DB, dependencias, temas o coordinadores de gestos: detener esa
  ampliación y reportar. Sin commit/push solicitados.
- Pruebas fallidas: resolver antes de instalar o entregar.
- Fallo de entorno/dispositivo: conservar evidencia y reportar ese límite;
  no borrar datos ni modificar la seguridad del teléfono.

## Verificación

- Tarjetas de notas/recordatorios con radio de 8 dp, igual a Agregar y a los
  avisos fijos. Feriado y salario preceden a `DayNotesList`; el botón conserva
  su ubicación. Persistencia, recordatorios, temas y gestos sin cambios.
- Comprobación existente de estabilidad ampliada con una nota con aviso en
  fecha de feriado y de pago: aviso fijo encima de la nota y misma altura.
  Nombre y tags de pruebas conservados; sin pruebas nuevas de estilos.
- Suite canónica completa: **155/155**, 0 fallos y 0 omitidas. Compile/assemble
  debug, lint y performance/runner optimizados con R8 correctos. Lint:
  **0 errores, 6 avisos** preexistentes.
- Evidencia ignorada: `.build-outputs/plan048-validation.log` y
  `.build-outputs/plan048/final/`.
- Instalado con `adb install -r` en Redmi `25062RN2DL`, apertura `Status: ok`
  y proceso activo. SHA-256 local e instalado idénticos:
  `72abc7a6f50cc5cbf2bac87158f000a4245d35d4a4e20376283401866d60b621`.
- Datos y cambios previos conservados. Sin capturas, mediciones de FPS,
  commit ni push. Revisión visual disponible en el teléfono.
