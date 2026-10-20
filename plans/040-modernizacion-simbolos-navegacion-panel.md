# Plan 040: símbolos locales, Navigation 3 y arrastre actual

Fecha: 2026-10-19. Autorización: «arreglemos eso primero antes de ver que actualizar» (los tres puntos de la auditoría).
Base: saneamiento 038 y validación física 039; árbol inicial 1b0baa3. Archivo histórico ajeno sin seguimiento: conservarlo.

## Alcance autorizado

1. Sustituir los Material Icons usados por Material Symbols oficiales locales en `app/src/main/res/drawable/`; adaptar exclusivamente sus consumidores en `ui/screens/`, manteniendo medidas, tintes, descripciones, tags y mirroring direccional. Retirar `material-icons-core/extended` de `app/build.gradle.kts` y `gradle/libs.versions.toml`. Conservar procedencia en `docs/material-symbols.md` y licencia empaquetada en `app/src/main/assets/licenses/`.
2. Migrar los dos destinos de `MainActivity.kt` a Navigation 3 estable 1.2.0 y un estado de navegación guardable. Adaptar el catálogo/build solo para reemplazar Navigation 2 y sus dependencias necesarias. Conservar ViewModel compartido, borradores, mes/fecha seleccionados, flecha y regreso del sistema. Resolver la discrepancia documentada entre navegación actual (fade 150 ms) y AGENTS (400 ms) aplicando la convención de 400 ms, con movimiento reducido a 0 ms. No alterar la animación del pager (400 ms).
3. Migrar `MainScreen.kt`/`DayPanelSection.kt` a `AnchoredDraggableDefaults.flingBehavior`, incluido nested scroll. Conservar umbral posicional 50%, snap 150 ms (0 reducido), anclas/alturas, lectura del offset en layout y accesibilidad. La API oficial fija el umbral de velocidad en 125 dp/s y no permite configurar los anteriores 100 dp/s: adoptar ese valor explícitamente y validarlo, sin wrappers de velocidad ni falsear la densidad. Hacer explícita la animación de acciones programáticas.
4. Añadir regresiones funcionales de navegación/restauración/regreso y ampliar solo las pruebas de gestos necesarias bajo `app/src/test/`. Actualizar README/índice/este plan e informe de resultados. No actualizar en general AGP, Gradle, Kotlin, Compose BOM, Room, SDK ni otras bibliotecas.
5. Compilar y ejecutar suite completa/lint/debug y APKs optimizados con el validador existente. Evidencia en `.build-outputs/plan040/`. Para la comprobación física usar el runner/script existentes, teléfono autorizado desbloqueado y actualización `install -r` sin borrar datos; registrar límites si no está disponible.

## Fases y salida

| Fase | Salida | Estado |
|---|---|---|
| Símbolos | Recursos oficiales locales, sin referencias a Material Icons; compile debug | DONE |
| Navegación | Navigation 3, regresiones de navegación/restauración/regreso correctas | DONE |
| Panel | Sin APIs obsoletas de arrastre/settle; regresiones de anclas y nested scroll correctas | DONE |
| Validación | Suite sin exclusiones, lint/builds; resultado físico separado y documentado | DONE |

## STOP

- Cambios concurrentes no delimitables en archivos objetivo: conservar y detener esa edición.
- Necesidad de modificar DB/esquemas/datos, añadir funciones o actualizar bibliotecas ajenas a Navigation 3: detener esa ampliación y documentar evidencia.
- Recurso sin procedencia/licencia comprobable o cambio de semántica/tags/medidas sin justificación: no cerrar esa fase.
- Regresión funcional o pérdida de estado: resolver antes de cerrar; no renombrar tags ni relajar pruebas para ocultarla.
- Dispositivo ausente/bloqueado, firma incompatible o instalación rechazada: detener solo instalación/medición; conservar datos y completar verificación automatizada. No desinstalar ni cambiar ajustes globales.
- Muestra física incompleta o con pérdida de traza: excluirla y no afirmar mejora de fluidez.

Sin commit ni push por esta solicitud.

## Registro de ejecución

- Compilación inicial antes de migrar: correcta. El primer build de símbolos detectó un `autoMirrored` duplicado en vectores que ya lo traían; corregido antes de continuar y XML revisado.
- Los once símbolos proceden del commit oficial `49d4db35df873165d6bd6ba09b063c7dafbac2f4` de `google/material-design-icons`, familia Rounded, fill=1, 24dp. Sin generación de imágenes.
- Línea base instalada, antes de actualizar APK: `.build-outputs/bench-036/20261020-040509/`, 30 gestos y tres regresos desde Ajustes correctos; marcas finales de éxito presentes. FrameMetrics declara deadlines sospechosos como unavailable; la traza requiere contraste con FrameTimeline.
- Navigation 3 y símbolos: compilación Kotlin correcta; enlace de recursos correcto tras retirar el tint AppCompat del XML (Compose mantiene los tintes originales). Primeros intentos de pruebas sin ejecución por ese atributo y un import de método miembro inválido; no se cuentan como regresiones funcionales.
- Regresiones de navegación/calendario: **9/9 correctas**, sin exclusiones entre las seleccionadas. Tres nuevas comprueban destino/borrador tras restauración y orden del regreso del sistema, eliminación del borrador al cerrar destino y ausencia de destinos duplicados por pulsaciones repetidas. Pila guardada como nombres de enum mediante Saver y estado de cada entrada mediante decorador oficial; mismo ViewModel compartido. No se añade plugin de serialización.
- Diagnóstico KSP/AWT preexistente observado durante compilación de pruebas; no se atribuye al producto ni se declara resuelto. Sin actualización general de versiones.
- Panel/calendario: **17/17 correctas**, incluidas dos nuevas regresiones de liberación lenta a ambos lados del punto medio y expansión accesible con movimiento reducido. Las pruebas previas siguen cubriendo scroll antes de contraer, colapso desde el cuerpo expandido, ventanas pequeñas/densas, anclas alcanzables, gestos y ausencia de recomposición por cada píxel.
- El nested scroll comparte el FlingBehavior oficial y ejecuta sus cambios dentro de `anchoredDrag` para conservar exclusión mutua con el dedo. Convierte correctamente la velocidad restante del fling en velocidad consumida. El estado ya no se recrea por densidad o movimiento reducido; las anclas y el comportamiento se actualizan manteniendo el mismo estado.
- FrameTimeline de la línea base: 645/1295/634 muestras con predicciones completas de 11,667 ms, 20/26/20 App Deadline Missed y 63/624/602 muestras con jank clasificado (meses nuevos/horizontal repetido/vertical). Sin pérdidas/errores de buffer reportados; `traced_chunks_discarded=4` es un contador informativo global. Una sola ejecución no basta para demostrar mejora o regresión de fluidez.
- Validación completa: **126/126 correctas**, 0 fallos/omitidas y sin exclusiones (121 anteriores + 3 de navegación + 2 de panel). Debug/compile/lint correctos: 0 errores y los mismos cuatro avisos (`RedundantLabel`, dos `GradleDependency` de tests y `ModifierParameter`). Ambos APKs optimizados y runner compilan con R8 correctamente; código final del validador 0. Duraciones de Gradle: 3m46s suite/debug/lint y 5m55s optimizados.
- Grafo `performanceRuntimeClasspath` comprobado: Navigation 3 1.2.0; ausencia de Navigation 2 y Material Icons; Foundation 1.12.0 y Material3 1.4.0 permanecen bajo el BOM existente. Fuente/configuración identificada por 104 hashes SHA256 sin cambios durante la validación. Evidencia en `.build-outputs/plan040/{final/,source-sha256.csv,runtime-dependencies.txt,apk-sha256.csv}`.
- Tras el segundo aviso de teléfono preparado, ADB informó `device offline` al comprobar la pantalla: la instalación no llegó a iniciarse. Se detiene la instalación/medición mientras se comprueba la reconexión, conservando la app y datos existentes.
- Reconectado por el usuario: app actualizada con `install -r` correcto. Android canceló inicialmente el runner con `INSTALL_FAILED_USER_RESTRICTED`; se detuvo y se solicitó al usuario aceptar la confirmación del sistema. Reintento con el usuario preparado: correcto, sin cambiar ajustes, desinstalar ni borrar datos. Medición posterior iniciada en `.build-outputs/bench-036/20261020-042457/`.
- Identidad APK app: `5c7e6b9d64bf1fa66409c35b95d9b7f21037ae0f463d4965bdf8e45e3d9aae1c` (1.570.524 bytes); runner: `b051d00463d3bd987acfbe5746d1788dbcb3d3dcb95866582f4eb873e42f6bde` (17.912 bytes). App de referencia instalada antes del cambio: `4b1dd193167f2211eecf3ce526db2e20d64ee1e7be49b623cbad127797b1c935`.

## Resultado físico y cierre

Dos ejecuciones completas de la versión nueva: **60 gestos y seis regresos desde Configuración verificados**, con mes estable y gesto posterior funcional. Ambas terminan con `Verified gestures completed` e `INSTRUMENTATION_CODE: -1`. App actualizada mediante `install -r`, sin borrado de datos, y abierta al terminar con `Status: ok`.

Mismo Redmi `25062RN2DL`, API36, vertical, USB y refresco observado de 120 Hz. Batería 53%; temperatura 33,2 °C antes de instalar y 33,8/34,0 °C tras las capturas; estado térmico 0 en comprobaciones finales. Esto no garantiza igualdad térmica o de carga con la referencia. Se repitió la captura porque los primeros recuentos variaban mucho entre recorridos.

| Ejecución nueva | Recorrido | Superficies | App Deadline Missed | Jank clasificado |
|---|---|---:|---:|---:|
| R1 | Meses nuevos | 644 | 29 | 341 |
| R1 | Horizontal repetido | 1296 | 38 | 397 |
| R1 | Panel vertical | 631 | 22 | 616 |
| R2 | Meses nuevos | 643 | 16 | 109 |
| R2 | Horizontal repetido | 1297 | 24 | 794 |
| R2 | Panel vertical | 636 | 22 | 626 |

Las seis ventanas de FrameTimeline tienen predicciones de 11,667 ms para todas las superficies, sin duplicados, muestras sin terminar ni pérdidas/errores o descarte/sobrescritura de sus buffers. Los contadores globales informativos `traced_chunks_discarded=5/6` se distinguen de pérdidas de los buffers de cada captura. FrameMetrics mantiene deadlines sospechosos (`deadlineMisses/overrunP95=unavailable`); R2 vertical perdió un callback, separado de la integridad de FrameTimeline.

Evidencia posterior: `.build-outputs/bench-036/20261020-042457/` y `20261020-042719/`, con `instrumentation.txt`, `calendar.perfetto-trace` y `frametimeline.csv`. Analizadas con el Trace Processor oficial ya disponible y `scripts/calendar-frametimeline.sql`. Fechas de carpeta UTC; corresponden al 19 de octubre local. No se suben trazas ni se generan capturas UI.

**Conclusión:** las tres migraciones y su validación funcional están completas. La variación observada (meses nuevos 341→109; horizontal 397→794) no permite atribuir una mejora o regresión de fluidez a esta migración con estas pocas ejecuciones; no se comparan callbacks FrameMetrics como FPS. El perfil causal de rendimiento continúa en 025. Tampoco se certifican aquí TalkBack físico, restauración real tras muerte de proceso, migraciones antiguas ni toda la matriz de dispositivos/API.

Sin cambios generales de versiones, SDK, DB/esquemas, funciones, ajustes del dispositivo ni runner. Sin commit ni push. Persiste el diagnóstico interno KSP/AWT y los avisos generales de APIs de pruebas/Gradle obsoletas; el constructor y settle obsoletos del panel sí se retiraron. Se verificaron los 104 hashes de fuentes/configuración después de las pruebas y la licencia Apache-2.0 dentro del APK.

Comprobación final de identidad: el SHA256 del `base.apk` instalado coincide exactamente con el APK optimizado validado; evidencia en `.build-outputs/plan040/installed-apk-sha256.txt`.

## Entrega posterior

La solicitud posterior «commit y push» autoriza entregar y publicar este trabajo en `origin/main`. Los registros anteriores de ausencia de commit/push describen el cierre de implementación previo a esa solicitud.

- `42164e8`: Material Symbols locales y licencia, retirada de Material Icons.
- `1d8a36e`: Navigation 3, pila guardable y regresiones de navegación.
- `99bd846`: API actual de arrastre/snap y regresiones del panel.
- README, índice y este registro se entregan en un commit documental separado.

Los 104 hashes de fuentes/configuración siguen coincidiendo con el árbol validado. La separación de los archivos compartidos se hizo exclusivamente en el índice, conservando el árbol de trabajo; no se repiten pruebas por crear commits. El archivo histórico ajeno de `docs/superpowers/` queda fuera de la entrega, igual que APKs, logs y trazas ignorados. La referencia remota se comprobó sincronizada con la base antes de crear estos commits; la publicación exige comprobar el SHA remoto final.
