# Plan 039: validación física de la base saneada

Fecha: 2026-10-19. Autorización: «siguiente fase», después de cerrar las cuatro fases automatizadas de 038. El usuario confirmó la conexión del Redmi para continuar.

Estado: DONE. Tres ejecuciones físicas válidas y línea base FrameTimeline documentadas. Continúa el pendiente físico de 025 sobre el árbol saneado; no cambia el estado cerrado de 038.

## Alcance

- Usar el runner, captura Perfetto y consultas existentes de 025/036. No modificar producción, `app/src`, Gradle, catálogo, esquema, dependencias ni ajustes globales del teléfono.
- Actualizar este plan, 025, índice, seguimiento de auditoría e informe `docs/validacion-fisica-base-2026-10-19.md` con resultados y límites. Evidencia privada local bajo `.build-outputs/`, sin subir trazas a servicios externos.
- Leer puntualmente los dos APKs propios ya generados en las rutas conocidas `app/build/outputs/apk/{performance,androidTest/performance}/`, copiarlos a la carpeta de evidencia y calcular SHA256; no explorar directorios de build/cachés. Actualizarlos mediante `install -r` en el mismo Redmi autorizado por 025, conservando datos y comprobando firma compatible. Registrar que contienen la fase 4 local aún sin commit; un SHA de Git aislado no identifica ese árbol.
- No crear commits ni hacer push por esta solicitud. Preservar cambios locales de fase 4 y archivos históricos ajenos.

## Secuencia y salida verificable

1. **Precondiciones:** dispositivo ADB autorizado, despierto y desbloqueado, sin interacción durante el recorrido. Registrar modelo, API, orientación, versión instalada, batería/estado térmico disponible y refresco observado, sin cambiar ajustes. Si aparece una confirmación de instalación, la acepta el usuario.
2. **Identidad e instalación:** usar los APKs optimizados validados en fase 4 si siguen correspondiendo al árbol; recompilar solo si hace falta. Conservar hashes y logs. No desinstalar ni borrar datos ante incompatibilidad.
3. **Regresión física:** seis primeras visitas a meses distintos, doce gestos horizontales repetidos, doce verticales y tres regresos desde Configuración. Exigir verificaciones del runner, `Verified gestures completed` e `INSTRUMENTATION_CODE: -1`; el exit code de ADB no basta. No guardar cambios de configuración del usuario.
4. **Línea base:** capturar FrameTimeline y analizar localmente tres ventanas completas, predicciones y pérdidas por buffer. Repetir al menos tres ejecuciones válidas bajo condiciones comparables, conservando resultados por ejecución sin mezclar recorridos ni convertir callbacks FrameMetrics en FPS. Los deadlines sospechosos siguen como `unavailable`.
5. **Decisión:** registrar retrasos observados y variación entre ejecuciones. La captura actual evalúa presentación; no atribuye por sí sola el coste a composición, layout, CPU o GPU. Si hace falta perfil causal adicional, definir su captura y alcance antes de tocar renderizado. Una optimización y comparación antes/después requiere ese seguimiento concreto.

El cierre requiere regresión física correcta, evidencia completa de las repeticiones y un informe que distinga observación de hipótesis. No exige inventar una corrección si no hay un defecto demostrado.

## Límites

Esta fase no certifica TalkBack, backup/restauración del sistema, launcher API24/25 ni actualización desde cada DB histórica. Requieren sesiones y entornos propios; un Redmi API36 no las sustituye. Los cuatro avisos de lint y diagnósticos KSP/APIs obsoletas siguen registrados en 038.

## STOP

- Dispositivo ausente, no autorizado, dormido o bloqueado: detener instalación/medición y solicitar conexión o desbloqueo; no eludir restricciones.
- Firma incompatible o instalación rechazada: conservar datos, detener y reportar; no desinstalar.
- Runner fallido, ventana incompleta, pérdidas de traza o falta de analizador: conservar evidencia y excluir la muestra; no declararla válida.
- Necesidad de cambiar producción, instrumentación, dependencias, esquema, datos o ajustes globales: detener esa ampliación y documentar primero un alcance basado en evidencia.
- Conflicto con cambios locales: no sobrescribir ni incluir archivos ajenos.

## Registro

- ADB inicialmente operativo sin dispositivos. Tras solicitar conexión, el usuario respondió «ya»; aparece el mismo Redmi `25062RN2DL` en estado `device`.
- La última validación automatizada sigue siendo fase 4: 121/121, debug/lint y ambos APKs optimizados correctos. No se repite por cambios exclusivamente documentales.
- Actualización de app/runner mediante `install -r` correcta. Identidad y condiciones en el informe; fuentes sin cambios durante las mediciones.
- Tres ejecuciones completas: **90 gestos medidos y nueve regresos desde Configuración** verificados. Ambas marcas de éxito presentes en cada log. Nueve ventanas completas de FrameTimeline, todas con predicciones y sin pérdidas/errores reportados ni descarte/sobrescritura por buffer.
- Evidencia: `.build-outputs/bench-036/{20261020-034848,20261020-035042,20261020-035237}/` y `.build-outputs/phase5-2026-10-19/`. Las fechas UTC corresponden al 19 de octubre local.
- Siguen observándose retrasos de presentación y plazos sospechosos en FrameMetrics. No se modificó producción ni se declara mejora de FPS; perfil causal y comparación equivalente permanecen en 025.
- Cierre: [informe físico](C:/Users/usuario/Documents/Codex/Rolendario/docs/validacion-fisica-base-2026-10-19.md). App abierta con `Status: ok`, sin borrado de datos, commit ni push.
- Entrega posterior: el usuario solicitó «commit y push». Se autoriza commitear este registro y su informe junto con la documentación de 038, y publicar los commits pendientes. Las referencias a ausencia de commit/push anteriores describen el cierre de validación previo a esta solicitud.
