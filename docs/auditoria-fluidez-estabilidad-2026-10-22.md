# Auditoría de fluidez y estabilidad de Rolendario

Fecha: 22 de octubre de 2026. Base: `7799535` más los cambios locales previos del
plan 063. Alcance: aplicación Android actual, sin un síntoma específico comunicado.

Seguimiento posterior: el usuario autorizó aplicar las mejoras. La implementación
y su validación se registran en
[plan 065](C:/Users/usuario/Documents/Codex/Rolendario/plans/065-correcciones-estabilidad-fluidez.md).
Los hallazgos y resultados siguientes conservan la fotografía previa a los arreglos.

La base automatizada está sana, pero quedan cinco hallazgos de continuidad,
concurrencia y recuperación que conviene corregir. El mayor problema visible es
la pérdida de un borrador después de haber abierto una notificación y recrear la
pantalla. Hay dos oportunidades claras para reducir trabajo al mostrar notas o
reanudar la app; su impacto sobre fotogramas todavía debe medirse.

No se modificó código de la app, dependencias ni datos. Se conservaron los cambios
previos en `DayDetailPanel.kt`, `DayDetailHeaderTest.kt`, el índice de planes y 063.
No hubo instalación, commit ni push. El plan de esta auditoría es
[064](C:/Users/usuario/Documents/Codex/Rolendario/plans/064-auditoria-fluidez-estabilidad.md).

## Evidencia actual

| Comprobación | Resultado | Límite |
|---|---|---|
| Suite existente, forzada sin exclusiones | **180/180**, 0 fallos, 0 omitidas | JVM/Robolectric; no mide FPS |
| Kotlin, debug y lint | Correctos; **0 errores y 7 advertencias** de lint | Compilación incremental, sin limpieza global |
| App y runner `performance` | Build correcto, variante optimizada con R8 | Compilar no equivale a ejecutar en teléfono |
| Diagnósticos nuevos, fuera de `app/src` | 7 casos: 1 control correcto y 6 fallos que reproducen los cinco hallazgos | Fallos buscados, separados de la suite existente |
| Dispositivo | ADB consultado correctamente; lista vacía | Sin perfil físico actual ni medición de FPS |
| Diff | Sin errores de whitespace | Los cambios locales de 063 siguen presentes |

Evidencia en
[audit-064-20261022](C:/Users/usuario/Documents/Codex/Rolendario/.build-outputs/audit-064-20261022):
`full-validation.log`, `performance-build.log`, `lint-debug.xml`,
`diagnostics-run.log`, `diagnostics-extended.log`, fuentes diagnósticas y reportes
de lint. Los resultados de cada diagnóstico se conservan en los logs; la
configuración de Android mantuvo sus reportes de tests en la salida de build.
Son archivos locales ignorados por Git.

La primera ejecución del arnés externo no encontró tests porque se registró su
directorio como Java; se corrigió para Kotlin y después ejecutó todos los casos.
Ese intento también mostró el diagnóstico interno KSP/AWT ya conocido. No se
cuenta como defecto de la app ni como reproducción de un hallazgo. El acceso
inicial del sandbox a Gradle/ADB necesitó un reintento autorizado.

## Hallazgos de estabilidad y continuidad

Prioridades: P1, corregir primero por pérdida de trabajo del usuario; P2,
corrección importante de robustez/continuidad; P3, coherencia visual menor.

### F01 · P1 · Una notificación antigua puede hacer perder un borrador

**Código:** [MainScreen.kt:153](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/MainScreen.kt:153)
y [MainViewModel.kt:87](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:87).

Abrir un recordatorio incrementa `noteOpenSequence`. Aunque se consume
`noteOpenRequest`, la secuencia queda positiva. Al recrear la composición,
`LaunchedEffect(noteOpenSequence)` vuelve a ejecutar `editorDate = null`.

**Reproducción:** abrir recordatorio → Agregar una nota → escribir → restaurar la
pantalla. Desaparece `note_text`. El mismo recorrido sin apertura previa de
notificación conserva el texto. Ambos casos se ejecutaron sobre `MainScreen`,
no solo sobre el editor aislado. Simula la recreación de composición; no se hizo
una rotación física en esta auditoría.

**Propuesta:** atender cada solicitud una sola vez y conservar qué solicitud ya
se atendió al recrear. Una notificación nueva debe seguir abriendo su fecha.
Añadir la regresión al alcance de una corrección y comprobar también dos
notificaciones consecutivas y restauración del editor.

### F02 · P2 · El singleton de Room puede construir dos bases

**Código:** [AppDatabase.kt:37](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/data/database/AppDatabase.kt:37).

Se consulta `INSTANCE` antes de entrar al monitor, pero no se vuelve a consultar
dentro. Dos llamadas iniciales pueden ver `null`, esperar el bloqueo y construir
dos objetos consecutivamente. Activity y receivers tienen rutas de acceso desde
hilos distintos.

**Reproducción determinista:** mantener el monitor, lanzar dos accesos hasta que
ambos esperen en él y liberarlo. Las referencias devueltas son distintas. La
prueba usa el constructor real de Room. No demuestra por sí sola corrupción de
datos ni un fallo visual; sí rompe la garantía de una única instancia y puede
separar los observadores de los escritores.

**Propuesta:** segunda comprobación de `INSTANCE` dentro de `synchronized`,
conservando `@Volatile`. No necesita cambiar esquema ni añadir otra capa de DI.
Comprobar referencia única y notificación de cambios entre consumidores.

### F03 · P2 · Los errores de lectura e inicialización salen sin manejar

**Código:** [MainViewModel.kt:99](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:99)
y [MainViewModel.kt:106](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:106).

El guardado tiene estado de error y reintento, pero la observación inicial del
rol y `checkAndPrepopulate()` no tienen una recuperación equivalente. Una
excepción de la fuente termina la corrutina de `stateIn` y se entrega al scope;
es el comportamiento documentado de
[stateIn](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/state-in.html).

**Reproducción:** dos inyecciones independientes de IOException, una al leer el
Flow y otra al inicializar. Ambas escapan de las corrutinas del ViewModel y hacen
fallar `runTest`. Esto confirma la falta de contención, no la frecuencia de
errores de almacenamiento en un teléfono. En producción puede convertirse en un
cierre inesperado en esas condiciones.

**Propuesta:** estado explícito de carga/error y reintento controlado, preservando
cancelación. Si se muestra la última configuración cacheada, distinguirla de una
lectura confirmada; no guardar defaults sobre datos desconocidos ni ocultar una
migración fallida. Mantener la prohibición de migración destructiva.

### F04 · P2 · Se pierde la ubicación del calendario al recrear el proceso

**Código:** [MainViewModel.kt:78](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:78)
y [MainScreen.kt:106](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/MainScreen.kt:106).

El ViewModel nuevo inicializa mes y selección en hoy. El coordinador hace
prevalecer ese estado sobre la página que sí se restauró. El ancla del panel
tampoco se conserva al recrear su estado.

**Reproducción:** navegar a abril de 2027, seleccionar el 15, restaurar el estado
guardado con un ViewModel nuevo. El resultado vuelve a octubre de 2026 y al día
22. Es una simulación controlada de la parte de estado afectada por muerte del
proceso; no es una ejecución de muerte de proceso por Android.

**Propuesta:** guardar mes/día como estado de navegación y restaurar el ancla
válida del panel. Mantener precedencia de una notificación nueva sobre una
restauración antigua. Android recomienda conservar selección y navegación ante
recreación iniciada por el sistema mediante mecanismos como
[SavedStateHandle y rememberSaveable](https://developer.android.com/develop/ui/compose/state-saving).

### F05 · P3 · Guardar una nota la mueve al final del día

**Código:** [DayNoteDao.kt:12](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/data/dao/DayNoteDao.kt:12)
y [DayNoteDao.kt:24](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/data/dao/DayNoteDao.kt:24).

La lista ordena por `rowid`, mientras la edición usa `REPLACE`. SQLite elimina y
reinserta la fila en ese conflicto, según su
[documentación de ON CONFLICT](https://www.sqlite.org/lang_conflict.html).

**Reproducción sobre Room:** crear A y B; editar A. El orden esperado `[a,b]`
termina como `[b,a]`. No hay pérdida de contenido, pero la tarjeta salta de lugar
y dificulta mantener el contexto.

**Propuesta:** actualizar conservando la fila, con UPDATE o un upsert compatible
con la versión vigente de Room. Verificar edición, rollback y entrega de avisos,
que también pueden pasar por ese DAO. No cambiar el orden de producto a última
modificación sin decidirlo explícitamente.

## Mejoras de fluidez que deben contrastarse con mediciones

### R01 · Reprogramación de avisos en el hilo principal

[MainScreen.kt:74](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/MainScreen.kt:74)
restaura los avisos en cada reanudación.
[DayNotesState.kt:42](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/DayNotesState.kt:42)
lo lanza en `viewModelScope`, y
[DayNoteRepository.kt:67](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/data/repository/DayNoteRepository.kt:67)
vuelve del DAO al contexto del llamador y recorre todos los pendientes. Cada uno
hace llamadas síncronas a PendingIntent/AlarmManager.

El trabajo en Main es verificable por la ruta; su duración y posible tirón no
están medidos. La mejora proporcionada es hacer esa operación segura para Main,
ejecutar sus llamadas de sistema fuera de él y evitar restauraciones simultáneas
redundantes. Conservar tokens, exclusión mutua y recuperación de avisos vencidos.
Medir reanudación con 0, 20 y 100 pendientes en datos de prueba. Véase la
[guía de corrutinas Android](https://developer.android.com/kotlin/coroutines/coroutines-best-practices).

### R02 · Todas las notas se componen aunque no estén visibles

[DayNoteEditor.kt:187](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayNoteEditor.kt:187)
recorre toda la lista, dentro del contenido desplazable de
[DayDetailPanel.kt:116](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayDetailPanel.kt:116).
No hay límite de cantidad por fecha; cada texto admite hasta 4000 caracteres.
Ocultar el panel retira su contenido y abrirlo vuelve a componerlo.

Medir apertura/scroll con 1, 20 y 100 notas. Si aparece coste relevante, usar
composición diferida por elementos con identidad estable, manteniendo la
cabecera fija y el traspaso de scroll entre notas y panel. No convertir el grid
de 42 días en lista diferida solo por analogía.

### R03 · Falta evidencia que permita atribuir y comparar los tirones

[calendar-frametimeline.pbtxt:7](C:/Users/usuario/Documents/Codex/Rolendario/scripts/calendar-frametimeline.pbtxt:7)
captura presentación y marcadores, pero no planificación CPU/frecuencias ni un
perfil suficiente del trabajo de renderizado. El
[runner:134](C:/Users/usuario/Documents/Codex/Rolendario/app/src/androidTestPerformance/java/com/example/CalendarGestureInstrumentation.java:134)
espera la pantalla antes de medir: el arranque, las notas, el teclado y los temas
quedan fuera de sus métricas actuales.

Completar una captura diagnóstica que permita separar composición, medida,
dibujo, trabajo de datos y espera del sistema. Comparar la misma interacción,
APK identificado, dispositivo, refresco y condiciones. Añadir arranque y
reanudación a los recorridos, además de meses nuevos/repetidos y panel.

El [script:61](C:/Users/usuario/Documents/Codex/Rolendario/scripts/Measure-CalendarGestures.ps1:61)
valida marcas de instrumentación, pero la integridad de la traza depende todavía
del análisis SQL manual. Conviene separar el resultado de gestos del de traza y
comprobar automáticamente ventanas, frames y pérdidas. Exigir API31+ para
[FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline).

Un perfil de inicio propio puede evaluarse después de medir; Compose ya incluye
un perfil de biblioteca. Su ausencia no prueba un defecto ni justifica prometer
un porcentaje de mejora. La
[guía oficial de perfiles](https://developer.android.com/develop/ui/compose/performance/baseline-profiles)
también exige comprobar el beneficio del perfil de la app.

## Propiedades que conviene preservar

- Un único coordinador de pager; `key(date)` conserva la identidad de las celdas.
- Offset del panel leído en medida/layout, y animación del contorno leída en
  dibujo. Las regresiones existentes verifican que el arrastre continuo no
  recompone el contenido por cada píxel; esto no certifica FPS.
- Guardados parciales transaccionales del rol, protección frente a duplicados,
  borradores de ajustes y errores de escritura recuperables.
- Room v7 con migraciones explícitas; pruebas de conservación de configuración
  y notas. No apareció evidencia que justifique una migración de tecnología.
- Avisos con tokens y controles contra entregas obsoletas, recuperación de
  pendientes y validación de permisos. No son alarmas exactas.
- Variante performance no depurable, R8 y pruebas sin exclusiones.

Las siete advertencias de lint son: etiqueta redundante, cuatro avisos de
versiones disponibles, parámetro Modifier y un recurso `symbol_today` sin uso.
No son siete problemas de rendimiento. Una actualización de dependencias no
sustituye resolver los hallazgos anteriores.

## Orden recomendado y criterios de aceptación

1. **Evitar pérdida de trabajo:** F01 y F03. Borrador conservado al recrear,
   notificaciones atendidas una sola vez, fallos de lectura/inicio contenidos y
   reintento sin sobrescribir datos.
2. **Consistencia:** F02, F04 y F05. Una sola instancia Room, misma fecha/mes al
   restaurar y mismo orden de notas al editar. Las regresiones diagnósticas deben
   integrarse en la suite y pasar después de los arreglos.
3. **Trabajo fuera del gesto:** R01 y medición de R02. Comparar con cargas
   controladas; mantener los tests actuales de scroll, anclas e identidad.
4. **Validación física:** R03, rotación/recreación, segundo plano, teclado, avisos
   con proceso ausente y reanudación. Comprobar también instalación/actualización
   y migración en API24/25: la suite de migraciones actual usa Robolectric API36
   con guardas SQL, no un motor físico antiguo.

No se detectó un motivo para reescribir la app ni para alterar sus duraciones de
150/400 ms. La revisión física de FPS, memoria durante uso prolongado, Doze,
reinicio, backup/restauración y TalkBack queda pendiente por falta de dispositivo;
no se presenta como aprobada a partir de pruebas JVM.

## Reproducción local

Validación estándar:

```powershell
.\scripts\Validate-Project.ps1 -Offline -IncludePerformance -OutputDirectory '.build-outputs/audit-064-20261022'
```

Diagnósticos separados, con JDK/SDK configurados como indica AGENTS.md. Las fuentes
solo se incorporan cuando se pasa el init script; una ejecución normal no las usa.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests '*AuditPersistenceTest' --tests '*AuditUiRestorationTest.draftSurvivesWithoutNotification' --tests '*AuditUiRestorationTest.consumedNotificationMustNotCloseLaterDraft' --offline --no-configuration-cache --no-parallel --max-workers=1 --init-script '.build-outputs/audit-064-20261022/diagnostics.init.gradle'
.\gradlew.bat :app:testDebugUnitTest --tests '*AuditStartupTest' --tests '*AuditUiRestorationTest.calendarStateMustSurviveSavedStateWithNewViewModel' --offline --no-configuration-cache --no-parallel --max-workers=1 --init-script '.build-outputs/audit-064-20261022/diagnostics.init.gradle' -PauditBatch=extended
```

Antes de corregir: primer lote, 4 casos, 1 correcto y 3 fallidos; segundo lote,
3 casos y 3 fallidos. Son expectativas de comportamiento que el código actual
incumple, no regresiones introducidas por cambios de esta auditoría.
