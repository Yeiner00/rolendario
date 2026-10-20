# Validación física de la base saneada

Fecha local: 2026-10-19. Plan 039, continuación del pendiente físico de 025 después del saneamiento 038.

## Resultado

Tres ejecuciones físicas válidas del árbol saneado: **90 gestos medidos verificados y nueve regresos desde Configuración**, con mes estable y gesto posterior funcional. No se encontraron fallos funcionales en esos recorridos. Las nueve ventanas de FrameTimeline están completas, con predicciones y sin pérdidas/errores de captura reportados por el analizador.

Persisten retrasos de presentación clasificados por FrameTimeline. La línea base permite preparar el perfil causal, pero no demuestra una mejora frente a la versión anterior ni identifica por sí sola el coste interno que debe corregirse. No se modificó código de producción en esta fase.

## Identidad y condiciones

- Mismo Redmi `25062RN2DL`, Android 16/API36, orientación vertical, superficie física 1080×2340. Desbloqueado; sin cambios globales de refresco, animación, ahorro o permisos. Refresco observado por el runner: 120 Hz.
- Alimentación USB durante las tres repeticiones. Batería 49%; temperatura reportada por Battery Service: 32,7 °C antes, 33,3/33,6/33,8 °C tras las ejecuciones. Thermal Service: estado 0 en las cuatro comprobaciones. Estos controles no garantizan una carga térmica idéntica ni eliminan actividad de fondo.
- App `versionName=1.1`, `versionCode=2`, variante performance no depurable y optimizada con R8. App y runner actualizados con `install -r`: ambos devolvieron `Success`, sin desinstalar ni borrar datos. No se guardaron cambios de configuración del usuario.
- Base Git `d4cf1d5` **más cambios locales de fase 4**. El SHA de Git no identifica por sí solo el código medido. Se conservaron copia de APKs, diff, hashes de fuentes y herramientas; el manifiesto de fuentes permaneció idéntico al finalizar.
- App SHA256: `4B1DD193167F2211EECF3CE526DB2E20D64EE1E7BE49B623CBAD127797B1C935`.
- Runner SHA256: `C2287C07F43654B93741D5E36D3153BE7527BEB3B491B2946C0ECD8BEFF8C83A`.

Los APKs son los compilados y validados en fase 4, posteriores a la última modificación de sus fuentes. La última suite automatizada sigue siendo **121/121**, con debug/lint y ambos APKs optimizados correctos; esta fase documental y física no repitió esa suite.

## Protocolo y evidencia

Cada ejecución verificó seis primeras visitas a meses distintos en un proceso nuevo (noviembre 2026–abril 2027), doce gestos horizontales repetidos y doce verticales, además de tres regresos desde Configuración. Los dos últimos recorridos tienen calentamiento previo. Las ventanas excluyen calentamiento/restauración y contienen pausas internas entre gestos. Primera visita no significa caché del sistema vacía.

Las tres ejecuciones terminaron con `Verified gestures completed` e `INSTRUMENTATION_CODE: -1`. Se usaron sin cambios `scripts/Measure-CalendarGestures.ps1`, `calendar-frametimeline.pbtxt` y `calendar-frametimeline.sql`, con Trace Processor local. Las trazas no se subieron a servicios externos.

Carpetas UTC bajo `.build-outputs/bench-036/` (las tres corresponden al 19 de octubre en Costa Rica):

- R1: `20261020-034848`.
- R2: `20261020-035042`.
- R3: `20261020-035237`.

Cada una conserva `instrumentation.txt`, `calendar.perfetto-trace`, `frametimeline.csv` y `trace-analysis.log`. `.build-outputs/phase5-2026-10-19/` contiene identidad de APKs/fuentes/herramientas, instalaciones, condiciones, resumen JSON y comprobación local de integridad de las nueve ventanas. Los artefactos están ignorados por Git.

## FrameTimeline por recorrido

Las columnas son conteos de muestras de superficie; las categorías pueden solaparse. `Jank clasificado` es la clasificación distinta de `None`; no es un contador exclusivo de fallos de la app. `App Deadline Missed` conserva la clasificación del analizador. No equivalen a FPS ni a una tasa calculada solo durante el arrastre.

| Ejecución | Recorrido | Muestras | App Deadline Missed | Jank clasificado | Buffer Stuffing |
|---|---|---:|---:|---:|---:|
| R1 | Meses nuevos | 646 | 21 | 192 | 172 |
| R1 | Horizontal repetido | 1295 | 20 | 669 | 652 |
| R1 | Panel vertical | 634 | 19 | 621 | 604 |
| R2 | Meses nuevos | 644 | 17 | 79 | 62 |
| R2 | Horizontal repetido | 1295 | 37 | 482 | 448 |
| R2 | Panel vertical | 634 | 26 | 626 | 600 |
| R3 | Meses nuevos | 642 | 15 | 131 | 111 |
| R3 | Horizontal repetido | 1296 | 43 | 425 | 388 |
| R3 | Panel vertical | 636 | 23 | 626 | 609 |

- Todas las muestras tienen token de superficie distinto y predicción correspondiente; cero predicciones duplicadas y cero muestras sin terminar. Las predicciones conservadas son de **11,667 ms** en las nueve ventanas. No se reemplazan por el inverso del refresco observado.
- Cero filas de pérdida/error o descarte/sobrescritura por buffer en la consulta de integridad. El contador global informativo `traced_chunks_discarded` vale 1/2/3; se conserva como contexto del servicio, separado de los contadores de estos buffers.
- Hay variación entre repeticiones, especialmente en las clasificaciones horizontales. Tres ejecuciones consecutivas de este dispositivo permiten describir esa variación; no permiten inferir significancia estadística o comparar libremente con trazas históricas.

## Hallazgos y decisión

1. **Los recorridos funcionales probados pasan sobre el árbol saneado.** Incluye cambio de mes, apertura/cierre del panel por gesto y retorno desde Configuración; no equivale a probar todas las funciones de la app en hardware.
2. **El pendiente de fluidez sigue abierto.** Hay `App Deadline Missed` en los tres recorridos y `Buffer Stuffing` frecuente, especialmente en el panel. Son observaciones de la ejecución instrumentada; el runner y sus consultas de accesibilidad también pueden contribuir al coste. No se atribuye el resultado a un componente ni al usuario real sin perfilar.
3. **FrameMetrics sigue sin certificar cumplimiento.** Las nueve muestras quedan `suspect_deadline`, con `overrunP95` y `deadlineMisses` como `unavailable`. Los máximos crudos alcanzan 3904,358 ms en meses nuevos, 15548,950 ms en horizontal repetido y 554,887 ms en vertical, frente a 11,667 ms en FrameTimeline. Además se perdió un callback de FrameMetrics en los meses nuevos de R1 y R2; esa pérdida de callbacks se distingue de la integridad de las trazas FrameTimeline. No se usan sus percentiles como FPS.

El siguiente alcance es un **perfil causal** que conserve FrameTimeline y añada información de ejecución de UI/RenderThread y CPU/GPU disponible en el teléfono. Debe distinguir arrastre, animación y reposo, cuantificar la perturbación del medidor y comprobar integridad de buffers antes de proponer cambios. Después, una corrección pequeña y una comparación con el mismo protocolo/APKs identificados. La captura actual no contiene evidencia suficiente para elegir precarga, reescribir layouts o ajustar animaciones.

## Cierre y límites

Plan 039 completado: regresión física correcta y línea base de tres repeticiones documentada. Plan 025 sigue abierto para atribución causal y comparación antes/después. La app quedó abierta tras un arranque `Status: ok`; los datos se conservaron mediante actualización, sin operaciones de borrado.

Siguen pendientes TalkBack, backup/restauración del sistema, launcher API24/25 y migraciones en motores/dispositivos antiguos. Tampoco se resolvieron los avisos de lint/toolchain registrados en 038. Sin cambios de producción, commit ni push en esta fase.

Entrega posterior autorizada mediante «commit y push»: las fuentes medidas de fase 4 se entregan en `3b92ada`, `6a7c488` y `ae3b12d`; este informe y los planes se incorporan en un commit documental separado. La comprobación SHA256 previa a los commits confirmó que las fuentes siguen siendo las medidas; se conservan los hashes de APK y del árbol original como identidad de la ejecución.
