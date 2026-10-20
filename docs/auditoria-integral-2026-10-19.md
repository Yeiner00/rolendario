# Auditoría integral de Rolendario — 2026-10-19

La base es pequeña y recuperable mediante cambios acotados. Antes de agregar funciones conviene corregir las migraciones y el guardado concurrente, hacer que las pruebas detecten esos errores y reconciliar el registro de deuda con la implementación. No hace falta reescribir la app ni agregar un framework de inyección.

Resultado: **15 hallazgos: 3 P1, 8 P2 y 4 P3**. P1 requiere atención antes de ampliar la base; P2 afecta comportamiento, confianza o compatibilidad; P3 corresponde a simplificación y mantenimiento. Las prioridades son una valoración de esta auditoría, no resultados de lint.

Este informe conserva la fotografía previa a las correcciones. El seguimiento actual y las verificaciones están en [plan 038](C:/Users/usuario/Documents/Codex/Rolendario/plans/038-saneamiento-por-fases.md); los probes diagnósticos originales corresponden al código auditado, no son la suite de aceptación de la implementación corregida.

## Alcance y evidencia

- Estado auditado: `d059957dfa543191d3514daff1a67c70bb22e901`, árbol de producto sin cambios locales al comenzar.
- Revisados los 24 archivos Kotlin de producción (2753 líneas), persistencia y esquemas v5/v6, recursos/manifiestos, configuración Gradle, suite local, runner de rendimiento, scripts e índice de planes. Se contrastaron planes relevantes con sus archivos reales y con Git.
- Se preservó el archivo histórico previamente untracked en `docs/superpowers/`; no se leyó ni modificó.
- No se modificaron fuentes de producción/pruebas existentes, dependencias, esquemas ni datos de usuario. Se añadieron este informe y el plan 037; diagnósticos temporales bajo `.build-outputs/audit-2026-10-19/`, ignorado por Git.

| Verificación actual | Resultado |
|---|---|
| Suite existente, forzando ejecución del task de tests | **86/86 correctas**, 0 fallos y 0 omitidas entre las seleccionadas |
| Captura de plantilla `GreetingScreenshotTest` | Excluida expresamente: escribe `app/src/test/screenshots/greeting.png`; no verifica una pantalla de Rolendario |
| `compileDebugKotlin`, `assembleDebug`, `lintDebug` | Correctos; lint: **0 errores, 15 advertencias** |
| `assemblePerformance` y `assemblePerformanceAndroidTest`, propiedad performance | Correctos; construcción incremental, con reutilización de tareas ya válidas |
| Comprobaciones aisladas Kotlin/Robolectric | **4/4 correctas**: tres confirman comportamientos defectuosos; una descarta una sospecha |
| Decodificación de iconos con Pillow/libwebp | Los **10 WebP originales fallan** al decodificar |
| Formato de fecha con locale árabe, Java del entorno | Se producen dígitos que el parser ISO rechaza |
| Cambios de producto | `git diff -- app/src ...` vacío |

Los cuatro probes verifican el comportamiento observado, no la aceptación de una futura corrección. La primera versión de uno esperaba una incoherencia persistente al pedir un mes fuera de rango y falló: se comprobó que el coordinador corrige el mes al límite accesible. Se actualizó esa comprobación y se descartó ese supuesto hallazgo. La suite existente permaneció sin cambios.

Evidencia local: [baseline.log](C:/Users/usuario/Documents/Codex/Rolendario/.build-outputs/audit-2026-10-19/baseline.log), [probes-final.log](C:/Users/usuario/Documents/Codex/Rolendario/.build-outputs/audit-2026-10-19/probes-final.log), [performance-build.log](C:/Users/usuario/Documents/Codex/Rolendario/.build-outputs/audit-2026-10-19/performance-build.log), [lint-debug.xml](C:/Users/usuario/Documents/Codex/Rolendario/.build-outputs/audit-2026-10-19/lint-debug.xml), [icons.txt](C:/Users/usuario/Documents/Codex/Rolendario/.build-outputs/audit-2026-10-19/icons.txt). Estos diagnósticos son locales e ignorados; las conclusiones y referencias duraderas están en este informe.

## Lista priorizada

| ID | Prioridad | Hallazgo | Evidencia |
|---|---|---|---|
| F01 | P1 | Migraciones incompatibles con parte del Android soportado | Código + documentación oficial |
| F02 | P1 | Dos guardados pueden perder cambios entre sí | Reproducción determinista |
| F03 | P1 | Planes marcados DONE contradicen la implementación | Código + planes + Git |
| F04 | P2 | La UI confirma guardado antes de persistir y no representa errores | Trazado del flujo |
| F05 | P2 | Cobertura que no demuestra lo que anuncia y rutas importantes sin probar | Lectura de suite + probes |
| F06 | P2 | El borrador de ajustes se pierde al restaurar la pantalla | Reproducción con estado guardado |
| F07 | P2 | Estado de hoy incompleto y desactualizable | Probe de botón + lectura de estado |
| F08 | P2 | El selector de anclaje genera fechas dependientes del idioma del teléfono | Lint + reproducción del formatter |
| F09 | P2 | Iconos WebP de compatibilidad corruptos | Lint + decodificación |
| F10 | P2 | Semántica accesible de fechas y controles del panel incompleta | Inspección de semántica declarada |
| F11 | P2 | La interfaz no comunica el alcance anual de los pagos | Trazado datos–leyenda–README |
| F12 | P3 | Persistencia duplicada y consultas evitables | Trazado DAO–repositorio–prefs |
| F13 | P3 | Código muerto, imports copiados y pruebas de plantilla | Búsqueda de usos + lint |
| F14 | P3 | Ajustes concentra estado, validación y presentación; reglas de dominio dispersas | Inspección estructural |
| F15 | P3 | Catálogo, utilidades y verificación de build necesitan consolidación | Gradle + logs + documentación |

## Detalle y correcciones propuestas

### F01 — P1 — Migraciones no portables

[AppDatabase.kt:70](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/data/database/AppDatabase.kt:70) usa cuatro `ALTER TABLE ... DROP COLUMN` en 4→5 y 5→6. La app admite API 24 y usa el SQLite del sistema. Esa sintaxis apareció en SQLite 3.35; la tabla oficial de Android documenta versiones anteriores hasta API 33. Al actualizar una instalación con DB antigua en esos sistemas, la apertura puede fallar repetidamente. Una instalación nueva con DB v6 no recorre esas migraciones.

Fuentes verificadas: [SQLite 3.35](https://www.sqlite.org/releaselog/3_35_0.html), [versiones SQLite en Android](https://developer.android.com/reference/android/database/sqlite/package-summary). Algunos fabricantes varían la versión; no se afirma que todos los dispositivos de una API usen exactamente el mismo binario.

Corrección: reconstruir cada tabla con columnas explícitas y copiar los datos dentro de la migración. Validar datos y esquema final, incluyendo cadenas hasta v6 y un motor realmente antiguo. No usar migración destructiva ni crear esquemas históricos inventados. El plan 026 documenta esta solución, pero el archivo actual aún no la implementa. No se ejecutó una actualización física de DB antigua en esta auditoría.

### F02 — P1 — Actualizaciones perdidas en guardados simultáneos

[MainViewModel.kt:81](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:81) inicia dos operaciones independientes de leer–copiar–reemplazar para patrón y etiquetas. No hay serialización ni actualizaciones parciales por campo. Si ambas leen la fila antigua antes de escribir, la última escritura borra el cambio de la primera.

El probe usa el repositorio y ViewModel reales con un DAO controlado que permite ambas lecturas antes de las escrituras. Ambas escrituras terminan, pero patrón y etiquetas no sobreviven juntos. Es una reproducción determinista del intercalado, no una estimación de su frecuencia en uso normal.

Corrección: operación atómica de actualización en el repositorio/DAO, o serialización que abarque lectura y escritura de toda modificación. Incluir también la inicialización: `checkAndPrepopulate` hace un SELECT seguido de REPLACE si no hay fila y puede competir con un primer guardado. Agregar una regresión que falle al retirar la protección.

### F03 — P1 — El registro de trabajo cerrado no es fiable

[plans/README.md:41](C:/Users/usuario/Documents/Codex/Rolendario/plans/README.md:41) marca 026–034 como DONE. Se comprobaron contradicciones concretas en los nueve:

- 026: permanece `DROP COLUMN`; no se compara el esquema final con JSON.
- 027: el test concurrente sigue siendo secuencial, el de precarga puede pasar desde el valor inicial y continúan los presupuestos wall-clock.
- 028: no hay pruebas identificables de la rama ≥600 dp ni de selección en el diálogo mes/año.
- 029: siguen `targetAnchor`, detector alternativo de cierre, APIs sin consumidores, imports copiados y plantillas.
- 030: siguen `remember(Unit) { LocalDate.now() }`, lectura duplicada de animaciones y leyenda de pagos incondicional.
- 031: AGENTS dice DB v5/38 pruebas y README presenta v5 en el mapa de persistencia; DB real es v6. También sigue diciendo que `plans/` no está versionado, aunque `git ls-files plans` devuelve los planes.
- 032: Room, Lifecycle y Coroutines conservan claves de versión independientes con valores iguales.
- 033: no existe el guard `lastCachedConfig` que declara el plan; se mantiene la duplicación descrita en F12.
- 034: los cuerpos de ajustes siguen dentro de una única función de 445 líneas.

El commit `049c056` agrega esos planes y el índice; su diff solo contiene documentación. El diff desde `1183181` hasta HEAD para AppDatabase, SettingsScreen, MainViewModel y MainViewModelSaveTest está vacío. Esto prueba la discrepancia en este árbol; no determina si existió implementación en otro checkout.

Corrección: reconciliar cada estado con archivos, commit y verificación concreta. Ejecutar de nuevo lo pendiente con un plan actualizado, respetando las STOP conditions antiguas. No confiar en las casillas marcadas como evidencia de implementación.

### F04 — P2 — Éxito anticipado y errores de persistencia sin estado

[SettingsScreen.kt:357](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/SettingsScreen.kt:357) lanza el guardado, muestra éxito y vuelve a las opciones inmediatamente. En etiquetas sucede la misma confirmación anticipada. Los métodos devuelven `Unit`; la UI no puede esperar el resultado, mostrar progreso o conservar el formulario ante un fallo. Las coroutines de escritura no manejan errores y [MainViewModel.kt:107](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:107) actualiza prefs antes de escribir Room.

Ante un fallo real de disco/DB, puede aparecer una confirmación falsa y quedar caché distinta de la fila persistida; la excepción tampoco tiene una vía de recuperación de UI. No se indujo un fallo de disco real.

Corrección: resultado explícito/estado de guardado, confirmar y navegar tras éxito, error visible recuperable y estrategia única para mantener Room y caché coherentes. Resolver junto con F02.

### F05 — P2 — Pruebas verdes con huecos relevantes

[MainViewModelSaveTest.kt:136](C:/Users/usuario/Documents/Codex/Rolendario/app/src/test/java/com/example/ui/viewmodel/MainViewModelSaveTest.kt:136) espera a que termine el primer cambio antes del segundo: no prueba concurrencia. El test de precarga acepta 8/8 desde el StateFlow inicial sin consultar la fila. `awaitPrepopulate` silencia errores y acaba sin fallar al agotar el plazo.

[AppDatabaseMigrationTest.kt:27](C:/Users/usuario/Documents/Codex/Rolendario/app/src/test/java/com/example/data/database/AppDatabaseMigrationTest.kt:27) declara `MigrationTestHelper`, pero las pruebas invocan migraciones manualmente sobre API 36 y no validan el esquema exportado final ni todas las cadenas hasta v6. La prueba de cantidad de grids solo exige ≥1. Las pruebas de rendimiento de utils conceden 1–2 segundos a cantidades muy pequeñas de trabajo.

También faltan cobertura identificable de la rama ancha y del diálogo mes/año, fallos de escritura/restauración de formularios, y casos de cálculo con anclaje FREE y fechas anteriores al anclaje con expectativas independientes. Las pruebas de consistencia entre dos métodos no sustituyen esos oráculos.

Corrección: primero regresiones capaces de fallar para F01/F02/F04/F06; luego matriz pequeña de compatibilidad, rama ancha, diálogo y límites del cálculo. Mantener las regresiones útiles de gestos y la identidad de sus tags.

### F06 — P2 — Borradores no restaurables

[SettingsScreen.kt:72](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/SettingsScreen.kt:72) guarda los seis campos mediante `remember(config)`, mientras la subpantalla usa `rememberSaveable`. Al recrear la composición, la subpantalla se restaura pero el formulario vuelve a lo persistido. Una nueva emisión de `config` también puede reinicializar todos los campos durante una edición.

Probe confirmado con `StateRestorationTester`: escribir 9 en días trabajados, restaurar estado y observar 8. Esto demuestra restauración de composición con estado guardado; no fue una rotación física.

Corrección: estado de borrador restaurable con inicialización explícita y política de campos modificados; aplicar nuevas configuraciones sin borrar una edición activa.

### F07 — P2 — Fuente de fecha actual inconsistente

[MainScreen.kt:219](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/MainScreen.kt:219) deshabilita Hoy cuando el mes visible es el actual, aunque esté seleccionado otro día. El probe confirma que el usuario no puede usar esa acción para volver al día actual dentro del mismo mes.

[CalendarGrid.kt:76](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/CalendarGrid.kt:76) congela `LocalDate.now()` para la vida de la composición. Tras medianoche o una reanudación prolongada, el marcador puede conservar el día anterior. No hay fuente observable compartida de hoy; ViewModel y UI consultan el reloj separadamente.

Corrección: definir una única fecha actual refrescada al reanudar/cambiar el día, con reloj inyectable para probarla; habilitar Hoy según mes y fecha seleccionada. La congelación se estableció por lectura de código, sin esperar un cambio físico de día.

### F08 — P2 — Fecha de anclaje sensible al locale

[SettingsScreen.kt:279](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/SettingsScreen.kt:279) usa `String.format` sin locale para construir el valor que después debe parsearse como ISO. Lint lo detecta. Se reprodujo con el formatter del JDK: un locale árabe genera dígitos localizados y `LocalDate.parse` rechaza el resultado.

Corrección: `LocalDate.of(year, month + 1, day).toString()` para el dato persistido; formato localizado únicamente al presentar. La reproducción verifica el formatter/parser, no un toque en el selector nativo en un teléfono árabe.

### F09 — P2 — Diez recursos WebP inválidos

Los iconos de `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher[ _round].webp` fallan en Pillow/libwebp. Lint informa tamaños absurdos en dos advertencias `IconDipSize`. Los bytes contienen secuencias compatibles con haber convertido contenido binario a UTF-8 desde Latin-1. Una reversión solo en memoria recuperó cuatro imágenes decodificables; las otras seis siguen fallando. No se escribió ninguna imagen.

Impacto potencial: recursos fallback para API 24–25, donde no se usa el icono adaptativo `mipmap-anydpi-v26`. No se verificó el aspecto del launcher ni un crash en ese hardware; las versiones modernas tienen iconos adaptativos vectoriales distintos.

Corrección: recuperar originales válidos o producir los fallbacks desde el recurso vectorial vigente, validar las diez decodificaciones y comprobar API 24/25. Evitar una conversión de texto masiva como supuesto arreglo.

### F10 — P2 — Accesibilidad parcial

[CalendarGrid.kt:180](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/CalendarGrid.kt:180) anuncia número de día y estado, sin mes/año, aunque cada grid incluye días de meses adyacentes; tampoco usa las etiquetas personalizadas en esa descripción. [DayPanelSection.kt:175](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/DayPanelSection.kt:175) declara acción accesible para abrir el panel oculto, pero no acciones equivalentes para cerrarlo o cambiar de ancla cuando está visible.

Corrección: fecha completa y estado accesible consistente; acciones de panel para los estados alcanzables conservando el control por deslizamiento y sin convertir la pestaña en botón. Verificar con semántica y TalkBack. Esta auditoría comprobó las declaraciones; no ejecutó una sesión TalkBack.

### F11 — P2 — Cobertura de pagos poco clara para el usuario

[PayDayConfig.kt:8](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/utils/PayDayConfig.kt:8) contiene exclusivamente 2026 y retorna null para otros años. [CalendarLegend.kt:83](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/screens/CalendarLegend.kt:83) muestra Día de pago siempre. Al navegar a 2027, una ausencia de datos parece ausencia de pagos. README también afirma que pagos se retiró, aunque los marcadores y tarjetas están activos.

Corrección: comunicar el alcance disponible y ajustar la leyenda al mes; reconciliar documentación. Incorporar tablas 2027 u otras poblaciones requiere fuente oficial y decisión de producto aparte. No se auditó legalmente el calendario ni se certificó la tabla salarial de 2026.

### F12 — P3 — Trabajo de persistencia redundante

[ShiftRepository.kt:25](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/data/repository/ShiftRepository.kt:25) hace comprobación/SELECT y luego obtiene la primera emisión mediante otra lectura para cada guardado. [MainViewModel.kt:50](C:/Users/usuario/Documents/Codex/Rolendario/app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt:50) copia la configuración a prefs al recibir Room, y `saveConfig` ya la copió antes. Son dos invocaciones de escritura del snapshot por un cambio guardado con observador activo; SharedPreferences puede optimizar físicamente valores idénticos.

Corrección: definir Room como autoridad, lectura suspendida directa/actualización atómica y caché con deduplicación. Mantener el arranque rápido solo si se justifica su beneficio. Resolver después de integridad y errores; no confundir esta simplificación con una mejora medida de FPS.

### F13 — P3 — Poda incompleta

- `targetAnchor` no tiene consumidor de producción; sus tests prueban un algoritmo distinto del que usa `AnchoredDraggableState`.
- Las dos llamadas productivas a `DayDetailPanel` fijan `enableSwipeToClose = false`; queda un detector alternativo muerto con umbral de 80 píxeles y estado propio.
- APIs de feriados anuales/obligatorios sin consumidores en el árbol actual, además de métodos de navegación sin uso.
- Se repitieron bloques de unos 60 imports en componentes mucho menores. Lint detecta siete colores de plantilla sin uso.
- Persisten `2 + 2`, lectura de nombre de app y captura de un Text genérico; Roborazzi y su plugin se conservan para esa plantilla, sin cobertura visual del producto.

Corrección: retirar rutas sin consumidores junto con sus pruebas/dependencias exclusivas, optimizar imports y borrar recursos muertos. La búsqueda de usos debe preceder a cada eliminación. Mantener las pruebas funcionales reales; no sustituirlas por nuevas capturas innecesarias.

### F14 — P3 — Responsabilidades e invariantes dispersas

`SettingsScreen.kt` tiene 445 líneas y reúne navegación interna, seis campos, validadores, selector nativo, persistencia y presentación de ambas opciones. El ViewModel depende de Android/prefs, y las reglas de entrada viven en UI. `ShiftConfig` admite valores arbitrarios; el cálculo los corrige parcialmente en silencio y repite la fecha por defecto como literal. `ReferenceType` se parsea tolerantemente en dos lugares.

Corrección: separar formularios pequeños del contenedor de navegación, modelar borrador/guardado y llevar invariantes compartidas a una frontera de dominio. Centralizar defaults y conversiones. Mantener la Factory manual: el tamaño actual no justifica Hilt/Koin, una división en muchos módulos o una reescritura del coordinador de gestos.

### F15 — P3 — Higiene del build y verificación

[libs.versions.toml:7](C:/Users/usuario/Documents/Codex/Rolendario/gradle/libs.versions.toml:7) duplica versiones de Lifecycle, Room y Coroutines: hoy coinciden, pero facilitan divergencias futuras. Hay lecturas duplicadas de `ANIMATOR_DURATION_SCALE` en navegación y `Motion.kt`, y `buildConfig = true` sin consumidor productivo identificado. No hay workflows de CI versionados en este árbol; la validación depende de comandos manuales.

La compilación de probes volvió a imprimir una NPE interna de KSP/AWT y avisos de APIs de pruebas/Gradle obsoletas; terminó correctamente. La construcción performance con warning-mode all terminó correctamente. No se atribuyó la NPE a código de la app ni se estableció su causa raíz. Los avisos de versiones más nuevas en lint no son una recomendación automática de actualizar.

Corrección: una clave por familia, un helper de animaciones y una ruta reproducible de validación con conteo real y lint. Resolver diagnósticos de toolchain por separado, con reproducción mínima y versiones compatibles verificadas antes de actualizar. Unificar la documentación del JDK: el daemon declara Java 21 aunque la compatibilidad de fuentes sea 17. Automatizar estos checks en la integración cuando se acuerde el flujo del reviewer.

## Orden de saneamiento propuesto

1. **Integridad:** F01 y F02, con regresiones de esquema/datos/concurrencia que fallen antes del arreglo. Reconciliar F03 con evidencia por commit, sin ejecutar ciegamente planes antiguos.
2. **Guardado y estado:** F04, F06, F07 y F08. Recuperación ante errores, borradores y fecha actual probados.
3. **Confianza y compatibilidad:** cerrar huecos F05; reparar F09; validar semántica F10 y comunicación F11.
4. **Poda y estructura:** F12–F15 en cambios pequeños de una sola área, preservando la experiencia compacta y los gestos.

Criterio de salida para volver a agregar funciones: P1 resueltos y demostrados, guardado con resultado visible, borradores estables, actualizaciones de DB compatibles, suite con casos negativos reales y registro de deuda que coincida con el árbol integrado. No hace falta exigir cero advertencias cosméticas para comenzar a crecer.

## Aspectos conservados y límites

- Hay separación útil entre DAO, repositorio, ViewModel y cálculo; el proyecto sigue siendo pequeño. Room exporta el esquema, no se usa migración destructiva y no hay necesidad demostrada de un nuevo contenedor de DI.
- El coordinador único del pager, identidad por fecha y lectura del offset del panel en layout tienen regresiones útiles. No se propone cambiar precarga o animaciones sin evidencia.
- Se descartó una incoherencia persistente de cabecera/grid al exceder el rango: la comprobación mostró corrección al mes alcanzable.
- El [plan 025](C:/Users/usuario/Documents/Codex/Rolendario/plans/025-device-gesture-performance.md) mantiene pendiente el perfil causal y comparación equivalente de rendimiento. Sus mediciones previas son antecedentes documentados, no mediciones nuevas de esta auditoría. No se afirma mejora de FPS ni ausencia de tirones.
- No se instaló ni instrumentó un dispositivo; no hubo validación visual, TalkBack físico, backup/restauración del sistema, actualización real desde cada versión histórica ni verificación de un release firmado con clave de producción.
- No se hizo auditoría legal de feriados/pagos, análisis de vulnerabilidades de toda la cadena de dependencias ni escaneo exhaustivo de secretos en el historial. En el árbol actual Git no lista `.env`, `.jks`, keystores ni sus base64.
- La ejecución inicial de Gradle fue bloqueada por el sandbox al abrir la caché externa. La ejecución autorizada posterior sí terminó. No es un fallo del producto.

La fase realizada entrega diagnóstico y propuestas. Las correcciones de producto quedan pendientes; no se hicieron commits ni push.

## Seguimiento de correcciones — fase 1 del plan 038

Después del diagnóstico, el usuario autorizó crear el plan por fases y empezar las correcciones. La fase 1 quedó completada localmente:

- F01: las migraciones 4→5 y 5→6 reconstruyen la tabla con columnas explícitas; preservan datos y coinciden con los esquemas exportados. Hay validación adicional al abrir la base migrada mediante Room.
- F02: patrón y etiquetas se actualizan por columnas dentro de transacciones Room. La inicialización usa INSERT IGNORE. El ViewModel escribe la caché después del éxito de DB.
- F03: el índice y las notas de 026–034 distinguen lo pendiente de lo revalidado. AGENTS/README reflejan DB v6, planes versionados y el conteo actual.
- F05/F12 avanzaron parcialmente; quedan pendientes la cobertura restante, resultado de guardado, recuperación de errores y deduplicación de caché, entre otros hallazgos de fases 2–4.
- Verificación: cuatro fallos esperados antes de corregir producción, pruebas enfocadas 14/14 y suite completa final **91/91**; debug, lint, performance y APK de instrumentación correctos. Se excluyó únicamente la captura de plantilla. Lint conserva 15 advertencias y 0 errores.
- Sin cambios de esquema/versión DB, dependencias, UI o gestos. Sin instalación física, commit ni push.

El detalle reproducible y las limitaciones están en el [plan 038](C:/Users/usuario/Documents/Codex/Rolendario/plans/038-saneamiento-por-fases.md). Los apartados anteriores conservan el estado auditado original.

Entrega posterior autorizada por el usuario mediante «commit y push»: `7d3412e` contiene las migraciones y `809b295` el guardado concurrente. El informe y los planes se entregan aparte. La ausencia de commit/push indicada en los apartados anteriores corresponde al cierre de validación previo a esa autorización.

## Seguimiento de correcciones — fase 2 del plan 038

Autorizada mediante «siguiente fase» y continuada tras recuperar la ejecución del servicio de aprobación:

- F04: estado independiente de guardado por formulario; progreso y bloqueo de duplicados mientras persiste; éxito/navegación después de DB; error recuperable con aviso descartable y borrador conservado. La cancelación no se representa como fallo.
- F06: los seis campos y su baseline sobreviven a restauración de estado guardado; las emisiones de Room actualizan los campos sin editar. La confirmación del guardado normaliza solo el formulario correspondiente.
- F07: `today` compartido desde un reloj inyectable; refresco al iniciar/reanudar la pantalla, temporizador hasta medianoche y broadcasts de fecha/hora/zona. El refresco conserva selección y mes; Hoy funciona también con otro día seleccionado en el mes actual.
- F08: el selector construye `LocalDate` y persiste ISO; probado con el diálogo nativo bajo Robolectric y locale de formato árabe.
- F12: un único escritor de prefs observa Room durante la vida del ViewModel y deduplica configuraciones; el resultado tardío de un guardado no puede sobreescribir la caché más reciente. Las transacciones parciales de fase 1 permanecen intactas.
- Verificación: **4 fallos esperados antes del arreglo**, **18/18** pruebas enfocadas finales y **109/109** en la suite completa seleccionada; debug correcto y lint con **0 errores, 14 advertencias**, ninguna nueva. Se excluye la misma captura de plantilla.
- Builds performance y APK de instrumentación correctos, incluida optimización R8. Sin validación física, capturas, commit ni push de fase 2. No se afirma restauración real del sistema Android, prueba física de cambio de día o mejora medida de FPS.

F04/F06/F07/F08/F12 están corregidos y la fase 2 está completada localmente; evidencia y límites en el [plan 038](C:/Users/usuario/Documents/Codex/Rolendario/plans/038-saneamiento-por-fases.md). F05 sigue parcial; F09/F10/F11 se abordan en fase 3 y F13/F14/F15 en fase 4. La separación completa de formularios y las invariantes de dominio no se consideran resueltas por extraer el borrador.

Entrega posterior autorizada mediante «commit y siguiente fase»: `4e1f867` contiene las correcciones y regresiones de fase 2, `d3c2f3b` su documentación. Sin push.

## Seguimiento de correcciones — fase 3 del plan 038

- F05: pruebas funcionales de rama ancha, diálogo aislado e integrado, acciones accesibles, límites de anclas, anclaje FREE y fechas anteriores al anclaje con expectativas independientes. Los tres tests de utils con presupuestos amplios dejan de tratarse como benchmarks y contrastan resultados completos sin medir tiempo; se conservan nombres y tags históricos.
- F09: diez fallbacks regenerados desde los vectores vigentes, con script de mantenimiento y modo `--check`. Se decodifican por sharp/libvips y Pillow/libwebp, con dimensiones por densidad y alfa correctos; segunda regeneración idéntica con el mismo runtime. No se modifica el icono adaptativo vectorial.
- F10: las celdas anuncian día/mes/año, etiqueta personalizada y selección. El panel ofrece cierre y cambio entre anclas alcanzables cuando está visible, y conserva el control por gesto de la pestaña. La prueba ejecuta las acciones y comprueba que una ventana mínima no ofrece destinos inexistentes.
- F11: leyenda vinculada al mes visible: `Pago 2026` para el año disponible y `Pagos: sin datos` fuera de él, con descripción accesible del alcance. No se amplía ni cambia la tabla salarial.
- Verificación: 20/20 pruebas enfocadas iniciales y **119/119** en la suite completa final; debug y lint correctos, **0 errores y 12 advertencias**, ninguna nueva. Los tres defectos UI se reprodujeron antes del arreglo; otro fallo de prueba se corrigió esperando a que terminara la animación de la rama ancha.
- Builds optimizados y APK de instrumentación correctos, incluida optimización R8. Sin validación física de launcher API24/25, TalkBack o FPS; sin commit/push de fase 3. Se conservan DB, dependencias, coordinador del pager, tamaños y animaciones.

F05/F09/F10/F11 quedan corregidos dentro del alcance probado y la fase 3 está completada localmente; evidencia y límites en el [plan 038](C:/Users/usuario/Documents/Codex/Rolendario/plans/038-saneamiento-por-fases.md). F13/F14/F15 permanecen para fase 4. Los límites físicos de fases anteriores siguen vigentes.

Entrega posterior autorizada mediante «commit y siguiente fase»: `a7e17e9` (iconos), `5dff0a6` (calendario), `e8cb8dd` (pruebas utils) y `d4cf1d5` (documentación). Sin push.

## Seguimiento de correcciones — fase 4 del plan 038

- F13: retirados `targetAnchor` y sus dos tests aislados, detector alternativo del detalle desactivado por ambos callers, callbacks y métodos de navegación sin consumidor productivo, APIs anuales/obligatorias de feriados sin consumidores, colores sin uso, ejemplos y captura/PNG de plantilla. Roborazzi y su plugin dejan de ser dependencias. Se conservan los gestos reales y sus regresiones; limpieza de imports sin rediseñar UI.
- F14: Ajustes separa opciones, patrón, etiquetas y validadores; su contenedor de estado/navegación pasa de 486 a 170 líneas. Reglas de días, fecha, defaults y ReferenceType compartidas: validación antes del DAO, defensa para valores legacy en el cálculo y converter Room sin cambiar entidad/esquema. La caché publica fuente/resultado en un snapshot; el contraste concurrente no reprodujo el intercalado previo y se registra como comprobación adicional.
- F15: una versión por familia Lifecycle/Room/Coroutines, con comparación de versiones efectivas sin cambios; navegación usa el helper reducedMotion con keys explícitas y se retira BuildConfig sin consumidores. Espresso ya usado por el proyecto se declara también en el ámbito JVM para independizar Compose del plugin de capturas retirado. Scripts de validación versionados fuerzan tests, cuentan resultados y conservan lint/logs; no hay infraestructura CI nueva.
- Verificación: cuatro fallos esperados de entrada/cálculo antes del arreglo, 44/44 pruebas enfocadas tras extraer/podar y **121/121 en la suite completa final, sin exclusiones**. Debug y lint correctos: **0 errores, 4 advertencias**, ninguna nueva. Los seis casos nuevos compensan la retirada de cuatro tests de la suite anterior; la captura ya estaba excluida y el ejemplo Android no pertenecía a ella.
- Builds optimizados y APK de instrumentación correctos, incluida optimización R8. El validador versionado completó el flujo entero con código 0. Sin instalación física, capturas UI, commit ni push de fase 4. Persisten los diagnósticos KSP/AWT y APIs obsoletas ya conocidos; no se atribuyen a código de producto ni se declaran resueltos.

El [plan 038](C:/Users/usuario/Documents/Codex/Rolendario/plans/038-saneamiento-por-fases.md) conserva el detalle y las limitaciones. Restan cuatro avisos de lint no bloqueantes (label redundante, dos recomendaciones de versiones de tests y modifier del panel), el diagnóstico de toolchain y la validación física documentada. Esto no constituye una medición nueva de FPS, TalkBack, backup/restauración del sistema ni actualización física desde cada DB histórica.

**Estado actual:** las cuatro fases del saneamiento están completadas en su alcance automatizado, con seguimiento para los quince hallazgos. La fase 4 está local para revisión. Las verificaciones físicas y los diagnósticos anteriores permanecen como deuda explícita; no se declara una certificación de producción ni ausencia de toda deuda futura.

## Seguimiento posterior — validación física del plan 039

Tras «siguiente fase», se actualizaron app performance y runner en el Redmi autorizado mediante `install -r`, conservando datos. Tres ejecuciones válidas verificaron **90 gestos medidos y nueve regresos desde Configuración**, sin fallos funcionales en esos recorridos. Las nueve ventanas de FrameTimeline están completas, con predicciones y sin pérdidas/errores de captura ni descarte/sobrescritura por buffer reportados.

Persisten retrasos de presentación y plazos sospechosos de FrameMetrics; se conserva `unavailable` para su cumplimiento. Esta es una línea base del árbol saneado local, no una comparación antes/después ni una atribución causal. El [informe físico](C:/Users/usuario/Documents/Codex/Rolendario/docs/validacion-fisica-base-2026-10-19.md) conserva identidad de APKs, condiciones, resultados por repetición y límites. 039 queda DONE; 025 continúa con perfil causal y comparación pendientes. TalkBack, restauración del sistema y compatibilidad física antigua siguen aparte. Sin cambios de producción, commit ni push en esta fase.

Entrega posterior solicitada mediante «commit y push»: fase 4 commiteada por área en `3b92ada`, `6a7c488` y `ae3b12d`, con documentación aparte. Las fuentes coinciden con las validadas. Esta autorización publica también las fases 2–3 pendientes, conservando la historia y dejando fuera el archivo histórico ajeno; las notas anteriores sin commit/push corresponden al momento de cierre de cada validación.
