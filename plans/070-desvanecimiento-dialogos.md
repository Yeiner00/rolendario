# Plan 070: desvanecimiento breve de diálogos

Fecha: 2026-10-22. Autorización: «adelante, no instalar solo los cambios»
tras proponer entrada de 120 ms y salida de 90 ms por transparencia.

## Alcance autorizado

- Añadir un helper en `app/src/main/java/com/example/ui/anim/DialogFade.kt`
  y recursos `app/src/main/res/anim/dialog_fade_{in,out}.xml` y
  `app/src/main/res/values/dialog_animations.xml`.
- Aplicarlo en `DayNoteEditor.kt`, `SettingsDialog.kt` y `ThemePickerDialog.kt`:
  Agregar/Editar y sus confirmaciones, Rol, Etiquetas y Temas.
- Usar animaciones de ventana Android para conservar la salida cuando Compose
  retira el diálogo, sin retrasar callbacks, guardados ni descarte de borradores.
- Solo transparencia: 120 ms entrada / 90 ms salida a escala normal. Respetar
  la escala de ventanas del sistema y desactivar también con el helper existente
  de movimiento reducido. Sin cambios de tamaño, posición, datos o dependencias.
- Validar con la suite canónica, compilación y lint; registrar resultados aquí
  y en `plans/README.md`. La revisión visual queda a cargo del usuario.
- Sin instalación, pruebas físicas, commit ni push.

### Ampliación: Acerca de

Autorización posterior: «en otra sesión estoy agregando [...] acerca de,
para que revises que también tenga la animación nueva».
Se autoriza añadir únicamente el import y la llamada al helper compartido
en `app/src/main/java/com/example/ui/screens/AboutDialog.kt`, preservando
el contenido y callbacks del plan 071. Verificación acotada con compilación
debug y revisión del diff; el helper y sus recursos ya tienen la validación
canónica anterior. Sin instalación, commit ni push.

Ampliación completada: `AboutDialog` llama a `DialogFade()` desde el título,
como los otros AlertDialog. Conserva contenido, enlace y cierres existentes.
`compileDebugKotlin --offline --no-configuration-cache --max-workers=1`
correcto. Primer intento detenido por `generateDebugRFile` al limpiar salidas;
el reintento pasó sin modificar ni borrar archivos generados manualmente.
`git diff --check` correcto. Sin repetir la suite completa para estas dos líneas;
la prueba visual sigue a cargo del usuario.

## STOP conditions

- Cambio concurrente en archivos objetivo: revisar y preservar antes de editar;
  detener esa edición si no se puede delimitar.
- Necesidad de alterar persistencia, navegación, dependencias o callbacks para
  sostener la animación: detener y revisar el enfoque.
- Fallo atribuible al cambio en tests/build/lint: corregir sin excluir pruebas
  ni rebajar aserciones.

## Estado

DONE. Implementación y validación automatizada completas; revisión visual
pendiente del usuario. Árbol limpio al iniciar la implementación.

Implementación: helper compartido que configura `windowEnterAnimation` y
`windowExitAnimation` en la ventana obtenida mediante `DialogWindowProvider`.
La animación no requiere conservar formularios ocultos ni posponer `onDismiss`.
Referencias: [Window.setWindowAnimations](https://developer.android.com/reference/android/view/Window#setWindowAnimations(int))
y [proveedor de ventana de Compose](https://android.googlesource.com/platform/frameworks/support/+/521b662e466e9b88af2598468f369163ce265adb/compose/ui/ui/src/androidMain/kotlin/androidx/compose/ui/window/AndroidDialog.android.kt).

La validación usa `.build-outputs/plan070/`. El primer intento del wrapper
en sandbox no pudo abrir el lock de la caché global; se repitió con acceso
autorizado a la caché habitual. Durante la ejecución aparecieron cambios
concurrentes del plan 071 fuera de los archivos de implementación de 070;
se conservaron íntegros. No se atribuirá la validación de 070 a una revisión
visual ni a una certificación del trabajo de 071.

- Primera fase canónica correcta: **195/195**, cero fallos y cero omitidas;
  `compileDebugKotlin`, `assembleDebug` y `lintDebug` correctos.
- Lint: cero errores y 10 avisos (seis de versiones y cuatro de recursos ajenos
  al desvanecimiento, incluido `symbol_info` del trabajo concurrente). No se
  suprimen avisos ni se eliminan recursos como parte de 070.
- Los siete archivos de implementación de 070 conservan sus SHA-256 frente
  al manifiesto guardado durante la validación. XML válido y diff sin errores
  de whitespace. Aparece el diagnóstico AWT/KSP conocido, sin impedir el build.
- `assemblePerformance` y `assemblePerformanceAndroidTest` correctos, con
  optimización R8. Validación canónica completa con código de salida 0.
- Comprobación final: los siete archivos de implementación mantienen sus
  SHA-256 y `git diff --check` pasa. El trabajo concurrente queda preservado.
- Sin instalación, revisión física, commit ni push. La duración y apariencia
  percibidas quedan para la prueba manual posterior del usuario.

## Entrega acumulada autorizada

El 2026-10-22 el usuario solicita commit y push de todos los cambios pendientes.
El conjunto de 070/071/072 y el contorno de 073 vuelve a pasar la validación
canónica: 195/195, cero fallos/omitidas, debug/lint y ambos APKs optimizados
correctos. Lint: cero errores y siete avisos no bloqueantes. Evidencia local:
`.build-outputs/pre-push-20261022/`. Las fuentes conservan sus SHA-256 durante
la validación. APK preparado; revisión visual pendiente al conectar el teléfono.
