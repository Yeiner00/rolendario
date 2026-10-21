# Plan 046: tema oscuro carbón y oro

Publicación autorizada posteriormente: «commit y push de los cambios» (2026-10-20).

Fecha: 2026-10-20. Estado: DONE (validación automatizada e instalación).
Autorización: «Apliquemos el dos como oscuro», propuesta Carbón cálido y oro.

## Alcance autorizado

- `ui/theme/Theme.kt`, `CalendarAppearance.kt` y `ShiftPalette.kt`: fondos carbón,
  superficies gris cálido, trabajo marrón oliva, libres/botón/iconos oro mate,
  textos marfil y marcadores rosa/verde de la propuesta 2.
- `ui/screens/CalendarGrid.kt`: usar el gris neutro de la paleta también en las
  celdas del mes contiguo del modo oscuro, en vez de atenuar el color de turno.
- Actualizar la expectativa existente en `ThemeMenuTest.kt`; conservar los
  tests de contraste, selección y persistencia. README, índice y este plan.
- Tema claro, tamaños, notas, gestos, navegación y preferencia conservados.
  Sin imágenes, ondas, degradados, dependencias ni cambios de DB/Gradle.
- Validación canónica con APKs optimizados y runner; instalación con
  `adb install -r` en el teléfono disponible, conservando datos.

## STOP conditions

- Cambios ajenos no delimitables: conservarlos y detener esa edición.
- Necesidad de DB, dependencias, seguridad del teléfono o gestos: detener esa
  ampliación y reportar.
- Pruebas fallidas: resolver antes de instalar o entregar.
- Fallo de entorno/dispositivo: conservar evidencia y reportar ese límite.
  No borrar datos. Sin commit ni push solicitados.

## Verificación

- Paleta de la propuesta 2 aplicada en Material 3 y calendario: fondo `#141513`,
  superficies `#22231F`, trabajo `#3D392C`, libres/Agregar/iconos `#D2AB61`,
  textos marfil y días contiguos gris neutro. Sin recursos gráficos nuevos.
- Tema claro y preferencia sin cambios; se conservan geometría, tags, marcadores
  violetas de notas y coordinadores de gestos.
- Suite completa: **154/154**, 0 fallos y 0 omitidas. Compile/assemble debug
  correctos; lint: **0 errores, 6 avisos** preexistentes.
- Evidencia ignorada: `.build-outputs/plan046-validation.log` y
  `.build-outputs/plan046/final/`. Performance y runner optimizados con R8 correctos.
- Instalado con `adb install -r` en Redmi `25062RN2DL`; apertura `Status: ok`
  y proceso activo. SHA-256 local e instalado idénticos:
  `2d8b2a26c92ba7c7fc53d18ef96f5873f15b358be5c0a3960a54f905226472f6`.
- Sin capturas ni mediciones de FPS. La revisión visual queda disponible en el
  teléfono mediante «Tema → Oscuro». Cambios previos preservados; sin commit/push.
