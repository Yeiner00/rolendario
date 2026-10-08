# Plan 036: plazos fiables y primera visita a meses

Estado: DONE. Autorizado por el usuario el 2026-10-07: aplicar los puntos 1 y 2 tras la prueba física del plan 025. La optimización de la app y la separación de arrastre/animación/reposo quedan fuera de este plan.

## Alcance

- `app/src/sharedTest/java/com/example/GestureFrameStats.java` y `app/src/test/java/com/example/GestureFrameStatsTest.kt`: registrar distribución de plazos, detectar valores ausentes o extremos y no publicar contadores de cumplimiento fiables cuando el presupuesto es dudoso. Mantener duraciones separadas de validez de plazos.
- `app/src/androidTestPerformance/java/com/example/CalendarGestureInstrumentation.java`: recorrido inicial por seis meses distintos sin calentarlos; medir por separado del recorrido repetido. Verificar identidad de todos los meses y restaurar el mes inicial fuera de la medición. Marcadores de traza y diagnósticos acotados, sin nuevas dependencias.
- `scripts/` para configuración local de Perfetto y consultas/análisis FrameTimeline; README, informe, planes 025/036 e índice.
- Capturar en el mismo Redmi con la app performance existente y el runner actualizado mediante `install -r`; conservar datos. Artefactos propios solo en `.build-outputs/` ignorado; lectura puntual de APK/trazas/reportes propios permitida. No subir trazas del dispositivo a servicios externos.
- No cambiar código de producción, precarga, animaciones, versiones, dependencias ni ajustes globales del teléfono.

## Pasos

1. Agregar regresiones para plazos de varios segundos, presupuesto ausente en API 31+, distribución cruda y contadores parciales. El fallback por refresco sigue explícito en APIs antiguas.
2. Implementar el diagnóstico: umbral de sospecha conservador de 100 ms, declarado como heurística de plausibilidad (no umbral de jank ni plazo real universal). Conservar datos crudos; invalidar la conclusión de cumplimiento de toda la muestra si hay plazos sospechosos/ausentes o pérdida de informes. No sustituirlos silenciosamente por refresco. El límite inicial de 1000 ms se refinó al observar plazos crudos de cientos de ms frente a 11,667–20,833 ms en la porción conservada de FrameTimeline; el contraste completo sigue obligatorio.
3. Agregar seis visitas consecutivas a meses nuevos antes de cualquier calentamiento, con métricas y marcadores separados del caso repetido y del panel.
4. Ejecutar pruebas y builds; instalar el medidor, ejecutar y capturar FrameTimeline/atrace en el teléfono desbloqueado. Analizar localmente plazos esperados y jank por recorrido; contrastar sin equiparar automáticamente duración de FrameMetrics y presentación de FrameTimeline.
5. Documentar datos, límites y hallazgos. Commit acotado y push según la autorización existente, con verificación del SHA remoto.

## STOP

- Cambios concurrentes incompatibles: no sobrescribir; detener la parte afectada y reportar.
- Dispositivo dormido, desconectado o instalación rechazada: mantener builds válidas, solicitar desbloqueo/aceptación; no eludir bloqueos ni borrar datos.
- Firma incompatible: no desinstalar. Sin soporte FrameTimeline o analizador operativo: conservar evidencia y reportar el límite sin afirmar contraste exitoso.
- Necesidad de cambiar renderizado, dependencias, seguridad, datos o ajustes globales: detener esa ampliación.
- Ninguna traza, APK, secreto, keystore o archivo histórico entra al commit; no forzar push ante divergencia remota.

## Validación

- Suite final ejecutada: 87 pruebas correctas, 0 fallos, 0 omitidas. Cinco nuevas regresiones del medidor; nombres existentes conservados. Se actualizó la expectativa anterior de cumplimiento para una muestra incompleta, sin cambiar su nombre.
- compileDebugKotlin, assembleDebug, assembleDebugAndroidTest, assemblePerformance y assemblePerformanceAndroidTest correctos; el runner final fue recompilado con R8 tras refinar la heurística. Un intento mezcló testDebugUnitTest con la propiedad performance (AGP no expone ese task en esa configuración); se repitieron en configuraciones separadas, con éxito.
- Instalación `-r` de ambos APKs correcta, sin borrar datos. App performance SHA256 `8BB4AA2672138ADA6F0F05B2E34CDF40B071CA105B167A1BA6DADEF5A9AE03EE`; medidor final `EA0A70829301F7F7213EADC1F420694F4684CD011C1174FC22F84C5174056953`.
- Redmi API 36, 120 Hz observados. Seis meses nuevos verificados (noviembre 2026–abril 2027), 12 gestos horizontales repetidos, 12 verticales y tres regresos desde Configuración correctos. `Verified gestures completed` e `INSTRUMENTATION_CODE: -1`.
- Captura final propia: `.build-outputs/bench-036/20261008-054227/` (timestamp UTC; fecha local Costa Rica 2026-10-07). Tres ventanas completas; 640/1297/633 muestras de superficie con sus respectivas predicciones, todas de 11,667 ms. Sin pérdidas/errores reportados por Trace Processor, ni descarte/sobrescritura de los buffers 0/1. El contador global informativo `traced_chunks_discarded=7` permanece documentado, separado de los contadores por buffer.
- FrameMetrics reportó plazos de hasta 3787/15449/546 ms; los tres casos quedan `suspect_deadline`, con cumplimiento `unavailable` y distribución cruda conservada. No se equiparan informes duplicados de FrameMetrics con fotogramas presentados.
- FrameTimeline clasificó `App Deadline Missed` en 20/640, 29/1297 y 31/633 muestras; además hubo Buffer Stuffing. No se atribuye una causa interna sin perfil adicional, ni se afirma mejora de FPS. Resultados completos en el informe.
- La primera captura sobrescribió el inicio; la siguiente agotó el buffer de marcadores y no conservó el panel. Se excluyen como contraste completo. Configuración final: buffers separados de 32 MiB, sin categorías globales gfx/view; solo FrameTimeline y marcadores de la app. Se corrigió lectura de configuración mediante stdin soportado por Perfetto, sin cambiar permisos del teléfono.
- Script de captura ejecutado con recuperación de traza y cierre de su propio recorder; consultas SQL verificadas sobre la traza final. Validación sintáctica PowerShell correcta. Trazas y herramientas descargadas permanecen locales/ignoradas. La app quedó abierta (`Status: ok`).
