# Plan 043: ajuste visual de notas

Fecha: 2026-10-20. Estado: DONE (implementación y validación automatizada).
Autorización: quitar ayuda del panel vacío, acortar el botón a «Agregar», usar
esquinas como las tarjetas de feriado/pago, texto genérico en el editor y una
marca pequeña en cada fecha con notas; compartir color entre marca y botón.
El usuario solicita commit local e instalación para revisión.

## Alcance autorizado

- `DayNoteEditor.kt`, `DayDetailPanel.kt`, `CalendarGrid.kt`, `MainScreen.kt` y
  paleta de notas bajo `ui/theme`: textos, esquina de 8 dp y acento violeta.
- `DayNoteDao.kt`, `DayNoteRepository.kt`, `DayNotesState.kt`: observar solo las
  fechas distintas con notas para actualizar las marcas al guardar/borrar.
- Pruebas funcionales existentes de notas y nueva cobertura del marcador,
  incluida coexistencia con feriado/pago y retirada al borrar la última nota.
- README, índice y este plan. Sin cambios de esquema, dependencias ni gestos.
- El commit incluye la función de notas del plan 042 que sigue sin commitear y
  estos ajustes, como una sola entrega de notas del día. Excluir el archivo
  histórico ajeno bajo `docs/superpowers/` y los diagnósticos ignorados.
- Validación canónica offline con performance; commit local selectivo y después
  `adb install -r` del APK optimizado, comprobando hash y arranque. Sin push.

## STOP conditions

- Cambios ajenos concurrentes no delimitables: conservarlos y detener esa edición.
- Necesidad de modificar DB/esquema, dependencias o gestos: detener esa ampliación.
- Fallo de pruebas: corregir antes de commit/instalación.
- Fallo de entorno/dispositivo: conservar evidencia y detener esa validación;
  no cambiar seguridad ni datos del teléfono. No repetir inyección táctil ADB,
  ya rechazada por el dispositivo; revisión visual manual del usuario.

## Resultado

- Panel vacío sin texto de ayuda. Botón «+ Agregar», esquinas de 8 dp como las
  tarjetas de feriado/pago y acento violeta `#9F72E5`, con texto oscuro legible.
  Placeholder genérico: «Escribe una nota…».
- Punto violeta de 6 dp en la esquina superior izquierda de las fechas con notas,
  con contorno para distinguirlo sobre trabajo/libre; pago conserva su esquina
  derecha y feriado su posición inferior. La celda anuncia «con notas».
- Fechas distintas observadas desde Room, con actualizaciones al guardar/borrar
  y al abrir la app; la marca permanece hasta borrar la última nota del día.
  Sin cambios del esquema v7 ni del cálculo de turnos/feriados/pagos o gestos.
- Suite completa: **149/149**, 0 fallos, 0 omitidas. Debug, compile, lint y builds
  performance/runner correctos. Lint: **0 errores y 6 advertencias** preexistentes.
  El foco inicial fue 55/56 por usar el 28 de mayo como pago en el fixture;
  se corrigió al 27, según la tabla local, sin cambiar nombres, tags ni producto.
- Cobertura: marcador con feriado/pago y fechas adyacentes, separación geométrica,
  alta/baja desde el calendario contra Room y varias notas por fecha, incluida
  recreación del repositorio. La suite mantiene las regresiones de arrastre.
- Evidencia ignorada: `.build-outputs/plan043-validation.log` y
  `.build-outputs/plan043/final/`. La entrega local y la instalación posterior al
  commit se trazan en `final/device-verification.txt` (SHA del commit y ambos APK).
  La revisión visual física es manual; sin capturas ni inyección de pulsaciones.
- El diagnóstico KSP/AWT continúa siendo de tooling; Gradle terminó con éxito.
  El commit de notas incluye 042 y 043. Archivo histórico ajeno excluido; sin push.
