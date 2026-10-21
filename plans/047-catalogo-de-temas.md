# Plan 047: catálogo de siete temas

Publicación autorizada posteriormente: «commit y push de los cambios» (2026-10-20).

Fecha: 2026-10-20. Estado: DONE (validación automatizada e instalación).
Autorización: sustituir Claro/Oscuro por «Temas», mantener los dos estilos
actuales y añadir los cinco conceptos del escudo. Marino y oro es el predeterminado.

## Alcance autorizado

- `ui/theme/`: catálogo de siete paletas completas Material 3/calendario, identidad
  persistente y Marino y oro por defecto. Conservar Crema y dorado y Carbón y oro.
- `MainViewModel.kt`: guardar la elección por identidad en una nueva clave de
  preferencias; la antigua elección binaria deja de determinar el tema inicial.
  Así la actualización abre Marino y oro y las elecciones posteriores se conservan.
- `MainActivity.kt`: aplicar el tema elegido y su luminosidad a las barras.
- `MainScreen.kt`, `ThemeMenuItems.kt` y/o `ThemePickerDialog.kt`: entrada «Temas»
  en el menú y selector compacto, desplazable, con nombres, muestras de color,
  indicación claro/oscuro, selección y distintivo del predeterminado.
- `CalendarGrid.kt`: bordes visibles también cuando el color de selección
  coincide con el fondo de los días libres. Colores planos, sin imágenes ni ondas.
- Pruebas de preferencias, catálogo, contraste y selección/restauración. Los tags
  de las opciones originales y de navegación se conservan. Se ajustan las
  expectativas que describían el seguimiento del tema de Android, retirado por
  este requisito. README, índice y este plan.
- Validación canónica, APKs optimizados/runner e instalación con `adb install -r`
  si el teléfono está disponible. Mantener notas, patrón, etiquetas y fechas.

## STOP conditions

- Cambios ajenos no delimitables: conservarlos y detener esa edición.
- Necesidad de DB, dependencias, Gradle o coordinadores de gestos: detener esa
  ampliación y reportar. Sin commit ni push solicitados.
- Pruebas fallidas: resolver antes de instalar o entregar.
- Fallo de entorno/dispositivo: conservar evidencia y reportar ese límite;
  no borrar datos ni modificar la seguridad del teléfono.

## Verificación

- Siete temas con identidad estable, muestras y descripción claro/oscuro;
  Marino y oro aparece como predeterminado. «Temas» abre el diálogo desde el
  menú existente y la selección se aplica inmediatamente a toda la app.
- Nueva clave `app_theme`: las preferencias binarias anteriores no sustituyen
  el nuevo predeterminado; las siete elecciones posteriores se conservan.
- Primera ejecución enfocada: **9 pruebas, 8 correctas y 1 fallo** al guardar
  por primera vez el propio tema predeterminado. Corregido el retorno anticipado
  para escribir esa elección aunque su apariencia ya estuviera activa.
- El recorrido de interfaz de los siete temas, el cierre/restauración del
  selector, la navegación y el contraste de números/botón/bordes pasaron en esa
  ejecución. Tras corregir el guardado, suite canónica completa: **155/155**,
  0 fallos y 0 omitidas. Compile/assemble debug, lint y performance/runner
  optimizados con R8 correctos. Lint: **0 errores, 6 avisos** preexistentes.
- Evidencia ignorada: `.build-outputs/plan047-focused.log`,
  `.build-outputs/plan047-validation.log` y `.build-outputs/plan047/final/`.
- Instalado en Redmi `25062RN2DL` con `adb install -r`, apertura `Status: ok`
  y proceso activo. SHA-256 local e instalado coinciden:
  `e0544bae29d36f4bbeaa84de4847069365edadc2886412022e52bc8febd60d5f`.
- Datos y cambios previos conservados. Sin capturas ni mediciones de FPS.
  La revisión visual física queda disponible para el usuario. Sin commit/push.
