# Plan 055: textos simples para notas y recordatorios

Fecha: 2026-10-21. Solicitud: titular la ventana «Agregar nota o recordatorio»
y dejar solo «Escribe» en el cuadro. Commit local, sin instalación conforme a
la instrucción vigente del usuario.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/DayNoteEditor.kt`: título de alta,
  título de edición coherente y etiqueta única del campo, sin placeholder alterno.
- `plans/README.md` y este plan.
- Sin cambios de guardado, avisos, DB, dependencias, estilos ni tags.

## Verificación

Revisar textos y diff; ejecutar las pruebas existentes de notas y recordatorios,
compilación Kotlin y APK debug. No añadir pruebas que solo repliquen los textos.
Al ser un cambio de textos, no se requiere medición física ni instalación.

## STOP conditions

- Ediciones concurrentes no delimitables: conservar y detener esa edición.
- Necesidad de cambios funcionales o dependencias: detener esa ampliación.
- Fallo de validación: resolver antes del commit, sin relajar las pruebas.

## Estado

DONE. Títulos «Agregar nota o recordatorio» / «Editar nota o recordatorio» y
campo con etiqueta única «Escribe», sin placeholder alternativo al enfocarlo.

## Resultado

- **20/20 pruebas existentes correctas**, sin fallos ni omitidas, en
  `DayNoteEditorTest`, `DayNoteMarkerTest`, `DayNoteRemindersTest` y
  `DayNoteRepositoryTest`.
- `compileDebugKotlin` y `assembleDebug`: correctos; diff revisado.
- Evidencia: `.build-outputs/plan055/validation.log`. Ejecución offline con el
  init de validación canónico para forzar tests y registrar el recuento.
- Validación enfocada al cambio de textos; no se repitieron suite completa,
  lint ni APKs optimizados. Sin instalación ni revisión física.
- Commit local solicitado; sin push.
