# Plan 045: selector de tema claro y oscuro

Publicación autorizada posteriormente: «commit y push de los cambios» (2026-10-20).

Fecha: 2026-10-20. Estado: DONE (validación automatizada e instalación).
Autorización: añadir un selector claro/oscuro al menú de tres puntos y aplicar
al tema claro los colores de la referencia adjunta (crema, marrón y dorado).
Precisión posterior: solo colores; sin ondas, imágenes, degradados ni decoración.

## Alcance autorizado

- Preferencia local en `MainViewModel.kt`, con las SharedPreferences existentes;
  elegir Claro/Oscuro persiste entre aperturas. Antes de elegir se respeta el sistema.
- `MainActivity.kt` y `ui/theme/`: aplicar la elección a toda la app y las barras
  del sistema; paleta Compose nativa, sin imágenes ni dependencias.
- `MainScreen.kt` y `ThemeMenuItems.kt`: selector accesible dentro del menú existente.
- `CalendarGrid.kt`, `CalendarLegend.kt`, `DayDetailPanel.kt`: colores de fondos,
  superficies y selección de la referencia. Conservar tamaños, etiquetas,
  cuadrados de notas/pago, lógica de turnos, navegación y gestos existentes.
- Pruebas bajo `app/src/test/`: persistencia, cambio real de tema, menú y
  conservación del mes/día. README, índice y este plan.
- Preservar y revisar el diff previo del plan 044 en archivos compartidos.
- Validación canónica con performance/runner. Revisión física solo si hay
  dispositivo disponible; no sustituye mediciones de FPS.

## STOP conditions

- Cambios ajenos nuevos que no se puedan delimitar: detener esa edición.
- Necesidad de alterar DB, dependencias, Gradle o coordinadores de gestos: detener
  esa ampliación y reportar.
- Pruebas fallidas: resolver antes de entregar o instalar.
- Fallo de entorno/dispositivo: conservar evidencia y reportar ese límite;
  no borrar datos ni modificar seguridad. Sin commit ni push solicitados.

## Verificación

- Menú con opciones Claro/Oscuro y selección accesible. El cambio es inmediato,
  se conserva al reconstruir el ViewModel y no modifica mes/día ni el patrón.
- Paleta clara crema/marrón/dorado con colores planos en calendario, botón
  Agregar, ajustes y diálogos. Sin ondas, imágenes, degradados, nuevas sombras
  ni cambios de geometría; se mantiene el cuadrado violeta de las notas.
- Cuatro pruebas nuevas: persistencia y fallback del sistema, interacción real
  del menú con navegación/restauración y contraste de números/botón en ambos temas.
- Pruebas enfocadas correctas. Validación canónica: **154/154**, 0 fallos,
  0 omitidas; compile/assemble debug, lint y performance/runner correctos.
  Lint: **0 errores, 6 avisos** preexistentes. Persiste el diagnóstico KSP/AWT
  sin fallo del build; no se modificó el toolchain.
- Evidencia: `.build-outputs/plan045-validation.log` y
  `.build-outputs/plan045/final/` (ignorados).
- APK optimizado instalado en Redmi `25062RN2DL` con `adb install -r`;
  apertura `Status: ok`, proceso activo. SHA-256 local e instalado coinciden:
  `097464387fb69babf7419d8f1ef23f7c32af6159e6fcbad9f4fce706a68f0121`.
- La revisión visual de los colores queda disponible para el usuario en el
  teléfono; no se hicieron capturas ni mediciones físicas de FPS.
- Cambios previos del plan 044 preservados. Sin commit ni push.
