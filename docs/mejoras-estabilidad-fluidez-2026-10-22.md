# Mejoras de estabilidad y fluidez

Implementación del [plan 065](C:/Users/usuario/Documents/Codex/Rolendario/plans/065-correcciones-estabilidad-fluidez.md),
autorizada después de la auditoría 064, el 22 de octubre de 2026.

Seguimiento posterior: el [cierre del plan 066](cierre-estabilidad-2026-10-22.md)
resuelve seis advertencias de lint, certifica fisicamente la recreacion del
borrador y localiza dos objetivos de perfil. Los resultados de esta entrega
065 se conservan abajo como registro del APK y de la traza originales.

## Cambios

- **Borradores:** cada apertura desde un recordatorio se atiende una sola vez.
  Recrear la pantalla ya no vuelve a cerrar un editor abierto posteriormente.
  Otra notificación sigue pudiendo abrir su fecha.
- **Room:** se vuelve a consultar la instancia dentro del bloqueo de creación.
  Dos consumidores concurrentes reciben la misma base de datos.
- **Recuperación:** lectura e inicialización del rol tienen estado de carga,
  error y reintento. Un fallo conserva la caché y muestra una acción de reintento;
  el formulario no permite guardar hasta confirmar la configuración. La
  cancelación de corrutinas se propaga.
- **Continuidad:** mes, día, ancla del panel y solicitudes atendidas se guardan
  con SavedStateHandle, conectado a la Factory de la Activity. Se restauran al
  reconstruir el ViewModel, conservando la precedencia de una apertura nueva.
- **Orden de notas:** Upsert actualiza la fila existente; editar ya no mueve
  una tarjeta al final del día.
- **Avisos:** la consulta y las llamadas de reprogramación se ejecutan en un
  dispatcher IO. Reanudaciones solapadas comparten la operación activa; una
  reanudación posterior sigue restaurando avisos. Se conservan mutex y tokens.
- **Lista de notas:** LazyColumn compone las tarjetas cercanas a la vista con
  identidad estable. La cabecera queda fija y se conserva el traspaso de scroll
  entre lista y panel.

Se mantienen DB v7, esquemas, dependencias, datos y duraciones de animación.
El ajuste previo del botón Agregar del plan 063 se conserva, con superficie
compacta y área táctil de 48 dp. Sus aserciones de tamaño no se relajaron; solo
se adaptó la prueba de desplazamiento a elementos que aún no están compuestos.

## Medición del trabajo de composición

Misma prueba Robolectric, ventana 360×800 dp y panel de 320 dp, con notas de
aproximadamente 400 caracteres. Se cuenta la cantidad de tarjetas presentes en
composición antes de desplazar la lista.

| Notas del día | Antes | Después |
|---|---:|---:|
| 1 | 1 | 1 |
| 20 | 20 | 3 |
| 100 | 100 | 3 |

En los casos de 20 y 100 también se desplaza hasta la última tarjeta y se
comprueba su visibilidad. Esta evidencia confirma menos contenido compuesto
al abrir; no es una medición de milisegundos ni de FPS del teléfono.

Logs: `.build-outputs/plan065/notes-volume-before.log` y
`notes-volume-after.log`. La primera ejecución posterior detectó un problema
del test de avisos: esperaba también los observadores permanentes del scope.
Se corrigió la espera para seguir únicamente el Job de restauración y se
repitió la validación completa.

## Captura y análisis

La configuración de Perfetto ahora incluye planificación CPU, frecuencias,
renderizado, GC y Binder además de FrameTimeline y los marcadores existentes.
Usa buffers circulares, escritura y flush cada cinco segundos, más seguimiento
de creación/renombrado del proceso. Se contrastó con las guías oficiales de
[captura continua](https://perfetto.dev/docs/concepts/config) y
[planificación CPU](https://perfetto.dev/docs/data-sources/cpu-scheduling).
El script exige API31+. `Validate-CalendarTrace.ps1` comprueba automáticamente
las tres ventanas, muestras, predicciones, fotogramas inconclusos y pérdidas.
El resultado de instrumentación se distingue del de integridad de la traza.

Se contrastó el verificador con dos capturas históricas: aceptó
`20261020-042719` y rechazó `20261021-035054` por ausencia de ventanas. Esto
valida el control del arnés, no el rendimiento de los cambios actuales.

Ejemplo para una captura nueva, con teléfono visible y desbloqueado:

```powershell
.\scripts\Measure-CalendarGestures.ps1 -Serial <serial> -Adb <adb.exe> -TraceProcessor <trace_processor_shell.exe>
```

El análisis detallado sigue disponible en `scripts/calendar-frametimeline.sql`.
No se han añadido dependencias de benchmark ni un perfil de inicio sin antes
demostrar su beneficio.

## Verificación de entrega

- **193/193 pruebas correctas**, sin exclusiones ni omitidas. Son las 180
  anteriores más 13 regresiones de esta entrega.
- Kotlin, debug, lint y APKs performance/runner correctos. Lint: **0 errores y
  10 advertencias**; las tres nuevas señalan constructores vacíos de
  SavedStateHandle utilizados como defaults para tests. La Factory real entrega
  el handle restaurable de la Activity.
- Actualización optimizada instalada con `adb install -r` en Redmi 25062RN2DL,
  API36. SHA local e instalado iguales:
  `a7863a6c6eeae9a3d4bc9165e4488a29c8b445e960bccad5c5144e7ca623988e`.
- Una primera ejecución sobre la versión nueva verificó los **30 gestos**
  (6 meses nuevos, 12 horizontales repetidos y 12 verticales) y **3 regresos**
  desde Rol. La referencia anterior se detuvo al no alcanzar la semana compacta:
  no sirve para afirmar una mejora comparativa de FPS.
- Se intentó además una prueba nativa de escritura/recreación de borrador, pero
  la acción accesible SET_TEXT no llegó a introducir texto en este dispositivo.
  Se retiró ese experimento del runner. La regresión de borradores está cubierta
  por pruebas de restauración y no se declara certificada físicamente.
- Las capturas diagnósticas iniciales descartaron datos o usaron una
  configuración de escritura no apropiada; el nuevo verificador las rechazó.
  Se corrigieron modo de buffers, flush y seguimiento del proceso.
- **Captura final `20261022-164505` válida:** 30 gestos y 3 regresos desde Rol,
  `Verified gestures completed`, `INSTRUMENTATION_CODE: -1`, tres ventanas,
  predicciones completas, cero fotogramas inconclusos y cero pérdidas/errores
  en la sesión. El contador global `traced_chunks_discarded=15` queda como
  contexto del servicio y no como pérdidas de sus buffers.
- FrameTimeline registra 642/1302/661 muestras de superficie para meses nuevos,
  meses repetidos y panel, respectivamente. Siguen apareciendo retrasos de
  presentación, principalmente Buffer Stuffing, y 20/22/81 muestras con App
  Deadline Missed. No se atribuyen a una causa interna sin perfil causal ni se
  afirma mejora comparativa de FPS: falta una referencia anterior equivalente.
- FrameMetrics mantiene plazos anómalos en este dispositivo y los declara
  `unavailable`, como corresponde. No se sustituyeron por una tasa de refresco.
- App abierta al finalizar, SHA confirmado y registro AndroidRuntime vacío
  para su proceso final.

Evidencia bajo `.build-outputs/plan065/`: `final/`, `verification.json`,
`installed-after-sha.txt`, `device-verified-retry.log`, `frametimeline-final.csv`
y los logs de composición anteriores. La traza privada y su validación están
en `.build-outputs/bench-036/20261022-164505/`.
No se guardaron notas de prueba ni se cambió la configuración del usuario.
Sin commit ni push solicitados.
