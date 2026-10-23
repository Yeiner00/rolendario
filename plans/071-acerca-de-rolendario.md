# Plan 071: Acerca de Rolendario

Fecha: 2026-10-22. Autorización: agregar la opción propuesta; solo cambios,
sin instalar. El usuario realizará las pruebas físicas junto a otros cambios.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/MainScreen.kt`: entrada final del
  menú, apertura/cierre y estado restaurable del diálogo.
- `app/src/main/java/com/example/ui/screens/AboutDialog.kt`: icono existente,
  nombre, descripción, versión automática y enlace externo al repositorio actual.
- `app/src/main/res/values/strings.xml` y `drawable/symbol_info.xml`: textos y
  símbolo oficial del mismo origen/licencia que los símbolos existentes.
- `app/build.gradle.kts`: habilitar BuildConfig para consumir VERSION_NAME,
  sin modificar versionName, versionCode ni dependencias.
- `docs/material-symbols.md`, `plans/README.md` y este plan.
- Privacidad/contacto pendientes de contenido real; no inventar datos ni URLs.

## Ejecución y verificación

1. Agregar el diálogo Material con contenido desplazable y botón Cerrar;
   cerrar también con Atrás o toque exterior y al abrir un recordatorio.
2. Abrir GitHub mediante el navegador y manejar ausencia de una app compatible.
3. Ejecutar el validador canónico y revisar el diff. Reutilizar la suite existente;
   no añadir tests triviales ni generar capturas. Sin instalar, commit ni push.

## STOP conditions

- Cambios concurrentes en objetivos imposibles de delimitar: detener esa edición.
- Símbolo sin procedencia/licencia verificable: detener su incorporación.
- Necesidad de cambiar datos, dependencias o identidad/versionado: detener ampliación.
- Fallo de entorno persistente: conservar evidencia y reportar el límite.

## Estado

DONE: cambios y validación automática completos; revisión física a cargo del usuario.

## Resultado

- Opción final «Acerca de Rolendario», con símbolo oficial `info` y diálogo
  Material: icono existente, nombre, descripción, versión automática y GitHub.
- Se conserva `versionName = "1.1"` y `versionCode = 2`; BuildConfig se habilita
  para leer la versión, sin duplicarla en el texto ni añadir dependencias.
- Contenido desplazable, estado restaurable, cierre con Cerrar/Atrás/exterior;
  abrir un recordatorio también cierra Acerca de. Enlace HTTPS mediante ACTION_VIEW,
  con aviso si no existe una aplicación compatible. No se añaden permisos.
- Cambios concurrentes del plan 070 preservados, numeración propia 071 y alcance
  separado. La validación comprueba el árbol compartido; no prueba revisión física.
- Primer intento limitado por permisos de la caché Gradle; repetido con acceso
  autorizado. Una ejecución posterior chocó con un `R.jar` debug abierto por otra
  validación. Evidencia en `.build-outputs/plan071/concurrent-resource-lock.log`.
  Se esperó al cierre de la fase debug concurrente y se repitió el validador.
- Reintento: **195/195 pruebas correctas**, cero fallos y cero omitidas;
  compilación Kotlin y APK debug correctos. Lint: cero errores y siete avisos
  (`GradleDependency` x4, `NewerVersionAvailable` x2 y `UseKtx` x1; este último
  sugiere la extensión Kotlin para Uri.parse del enlace).
- `assemblePerformance` y `assemblePerformanceAndroidTest` correctos, con R8;
  validador completo terminado con código 0. KSP emitió un diagnóstico AWT
  no fatal durante la compilación optimizada, conservado en el log; no se
  modificaron toolchain ni cachés para ocultarlo.
- Evidencia del validador en `.build-outputs/plan071/`: full-validation.log,
  performance-build.log e informes lint-debug. El árbol recibió además cambios
  concurrentes ajenos de calendario/documentación, preservados sin editarlos.
- Sin instalación, capturas, pruebas físicas, commit ni push.

## Entrega acumulada autorizada

El 2026-10-22 el usuario solicita commit y push de todo lo pendiente.
Validación del conjunto en `.build-outputs/pre-push-20261022/`: 195/195,
cero fallos/omitidas, debug/lint y ambos APKs optimizados correctos;
cero errores de lint y los siete avisos ya registrados arriba.
Fuentes sin cambios durante la validación. La instalación y revisión manual
de Acerca de y sus cierres quedan para cuando se conecte el teléfono.

## Ajuste posterior de textos

2026-10-22. El usuario acepta la propuesta de usar «Acerca de» en el menú y
«Rolendario» como título del diálogo. Se autorizan `strings.xml` (etiqueta del
menú) y `AboutDialog.kt` (título con `app_name`, sin repetirlo en el contenido).
Se mantienen descripción, versión, enlace y comportamiento. Validación acotada
de recursos y compilación Kotlin; no requiere pruebas nuevas para dos textos.
STOP: cambios concurrentes no delimitables o necesidad de ampliar el alcance.
Sin nueva instalación, commit ni push como parte de este ajuste de textos.

Completado: menú «Acerca de», título «Rolendario» sin duplicar el nombre en el
cuerpo. `processDebugResources` y `compileDebugKotlin` correctos (código 0),
`git diff --check` correcto. KSP emitió el diagnóstico AWT ya conocido, sin
impedir la compilación. Cambio local pendiente de entrega e instalación.

Entrega posterior autorizada el 2026-10-22: «commit y instalar». Alcance:
commit local de los dos archivos de UI y este registro, compilación optimizada
e instalación con `adb install -r` conservando datos. No se solicita push.

`assemblePerformance --offline --no-configuration-cache` correcto, con R8 y
código 0. Log local en `.build-outputs/about-short-20261022/build.log`.
