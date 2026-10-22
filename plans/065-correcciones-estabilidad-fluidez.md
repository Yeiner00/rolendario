# Plan 065: correcciones de estabilidad y fluidez

Fecha: 2026-10-22. Autorización: «si todos son mejoras claras entonces
apliquemos» y teléfono disponible para probar.

## Alcance autorizado

- Corregir F01–F05 de la auditoría 064: consumo único de aperturas desde avisos,
  singleton Room, recuperación de errores de lectura/inicialización, navegación
  restaurable y orden de notas al editar.
- R01: reprogramar avisos fuera de Main y evitar tareas de restauración duplicadas.
- Fuentes: `MainActivity.kt`, `ui/viewmodel/{MainViewModel,DayNotesState}.kt`,
  `ui/screens/{MainScreen,SettingsDialog}.kt`, `data/database/AppDatabase.kt`,
  `data/dao/DayNoteDao.kt`, `data/repository/DayNoteRepository.kt`; pruebas de esas
  responsabilidades bajo `app/src/test` y runner nativo de
  `app/src/androidTestPerformance` para recrear un borrador sin guardarlo.
  Documentación y scripts de medición
  relacionados cuando sean necesarios para validar.
- Sin cambiar DB v7, esquema, versiones, dependencias, datos existentes,
  duraciones 150/400 ms ni coordinación continua del pager/panel.
- Preservar cambios previos del plan 063. No editar su botón ni las aserciones de
  tamaño/área táctil; adaptar únicamente las consultas de scroll si R02 lo requiere.
- Suite completa y builds/lint con `Validate-Project.ps1 -Offline -IncludePerformance`.
- Instalar con `adb install -r` la variante optimizada y su runner, conservar
  datos y probar en el teléfono ofrecido por el usuario. Medir recorridos y
  distinguir prueba funcional de evidencia física de fluidez.
- R02/R03: medir primero. Cambiar la lista o ampliar optimizaciones solo si la
  evidencia justifica el coste y se conservan scroll, anclas e identidad.
- Para R02 se autoriza medir cantidad de tarjetas compuestas con 1/20/100 notas
  y, si se confirma composición completa fuera de pantalla, usar LazyColumn en
  `DayDetailPanel.kt` y elementos con key en `DayNoteEditor.kt`, conservando la
  cabecera. Añadir pruebas de volumen y adaptar solo las de scroll afectadas.

## STOP conditions

- Cambio concurrente no delimitable en una fuente objetivo: preservar y detener
  esa edición.
- Necesidad de migración de esquema, dependencia o borrado de datos: detener esa
  ampliación y reportar.
- Dispositivo bloqueado/instalación rechazada/captura incompleta: conservar la
  evidencia y no declarar validación física satisfactoria.
- Regresión de gestos, restauración o persistencia: resolver antes de cerrar.

## Estado

DONE en el alcance implementado. Sin commit ni push solicitados.

Seguimiento 066: lint queda en cuatro avisos de versiones, el borrador supera
la recreacion fisica en Redmi y el perfil identifica precarga y medida/dibujo
del panel como objetivos. Ver plans/066-cierre-validacion-estabilidad.md; las
cifras siguientes documentan la entrega 065 original.

- F01–F05 corregidos con regresiones: 193/193 pruebas correctas, sin exclusiones.
- Avisos fuera de Main, reanudaciones solapadas deduplicadas; con 100 notas se
  componen 3 tarjetas iniciales en lugar de 100, conservando scroll y cabecera.
- Kotlin/debug/lint y builds optimizados correctos. Lint: 0 errores y 10 avisos
  (tres nuevos de constructores de SavedStateHandle usados como defaults de tests;
  la Factory real proporciona el handle de la Activity).
- APK optimizado instalado conservando datos y SHA local/instalado igual:
  `a7863a6c6eeae9a3d4bc9165e4488a29c8b445e960bccad5c5144e7ca623988e`.
- Redmi API36: 30 gestos y 3 regresos desde Rol correctos; traza final
  `20261022-164505` con tres ventanas, predicciones completas y sin pérdidas.
- El ensayo nativo de escritura del borrador no pudo introducir texto en este
  dispositivo y se retiró; la restauración de borradores está probada en
  Robolectric, sin certificación física de ese caso.
- Persisten retrasos de presentación en FrameTimeline. No hay comparación
  equivalente antes/después ni se afirma mejora de FPS o eliminación de tirones.
- Detalles y evidencia: `docs/mejoras-estabilidad-fluidez-2026-10-22.md` y
  `.build-outputs/plan065/verification.json`. Cambios previos de 063 conservados.
